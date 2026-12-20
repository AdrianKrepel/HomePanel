package pl.homepanel.app.updater

import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val changelog: String = ""
)

data class UpdateState(
    val currentVersionCode: Int = 1,
    val currentVersionName: String = "1.0.0",
    val isDeviceOwner: Boolean = false,
    val canRequestPackageInstalls: Boolean = false,
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val downloadProgress: Int = 0, // 0..100
    val availableUpdate: UpdateInfo? = null,
    val statusMessage: String = "Nie sprawdzono jeszcze aktualizacji",
    val lastError: String? = null
)

/**
 * Moduł automatycznej aktualizacji aplikacji HomePanel dla Android 10 (API 29+).
 *
 * Obsługuje 2 źródła:
 *  - URL do pliku `version.json` (`{"versionCode":2,"versionName":"1.0.1","apkUrl":"...","changelog":"..."}`)
 *  - Skrót repozytorium GitHub `użytkownik/repo` lub pełny URL `https://api.github.com/repos/.../releases/latest`
 *
 * Obsługuje 2 tryby instalacji:
 *  - Cicha instalacja (`PackageInstaller.Session`), gdy tablet ma aktywny Device Owner
 *  - Standardowe okno instalatora Android (`FileProvider` + `ACTION_VIEW`)
 */
class AutoUpdater(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun currentVersionInfo(): Pair<Int, String> {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.longVersionCode.toInt() to (info.versionName ?: "1.0.0")
        }.getOrDefault(1 to "1.0.0")
    }

    fun isDeviceOwner(): Boolean {
        return runCatching {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            dpm.isDeviceOwnerApp(context.packageName)
        }.getOrDefault(false)
    }

    fun canInstallPackages(): Boolean {
        return runCatching {
            context.packageManager.canRequestPackageInstalls()
        }.getOrDefault(false)
    }

    fun openUnknownSourcesSettings() {
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    suspend fun checkForUpdate(rawFeedUrl: String): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val feed = rawFeedUrl.trim()
            if (feed.isEmpty()) error("Podaj adres version.json lub repozytorium GitHub (np. jan/HomePanel).")

            val (curCode, _) = currentVersionInfo()
            val candidate = when {
                isGithubShorthand(feed) -> fetchFromGithubReleases("https://api.github.com/repos/$feed/releases/latest")
                feed.contains("api.github.com/repos/") -> fetchFromGithubReleases(feed)
                else -> fetchFromVersionJson(feed)
            }

            if (candidate != null && candidate.versionCode > curCode) candidate else null
        }
    }

    private fun isGithubShorthand(input: String): Boolean {
        return !input.startsWith("http://", ignoreCase = true) &&
            !input.startsWith("https://", ignoreCase = true) &&
            input.matches(Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$"))
    }

    private fun fetchFromVersionJson(url: String): UpdateInfo? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}: nie można pobrać $url")
            val body = resp.body?.string().orEmpty()
            val obj = JSONObject(body)
            val apkUrl = obj.optString("apkUrl").trim()
            if (apkUrl.isEmpty()) error("Brak pola 'apkUrl' w pliku version.json")
            UpdateInfo(
                versionCode = obj.optInt("versionCode", 0),
                versionName = obj.optString("versionName", "nowa"),
                apkUrl = apkUrl,
                changelog = obj.optString("changelog", "")
            )
        }
    }

    private fun fetchFromGithubReleases(apiUrl: String): UpdateInfo? {
        val req = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "HomePanel-Android")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("GitHub API HTTP ${resp.code}")
            val obj = JSONObject(resp.body?.string().orEmpty())
            val tagName = obj.optString("tag_name", "").removePrefix("v").removePrefix("V")
            val changelog = obj.optString("body", "").take(300)
            val assets = obj.optJSONArray("assets") ?: return@use null

            var apkUrl = ""
            var versionJsonUrl = ""
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name", "")
                val dl = a.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && apkUrl.isEmpty()) {
                    apkUrl = dl
                } else if (name.equals("version.json", ignoreCase = true)) {
                    versionJsonUrl = dl
                }
            }

            // Jeśli Release ma własny version.json — użyj go (ma dokładny versionCode!)
            if (versionJsonUrl.isNotEmpty()) {
                return@use fetchFromVersionJson(versionJsonUrl)
            }

            if (apkUrl.isEmpty()) error("Brak pliku .apk w najnowszym GitHub Release.")
            UpdateInfo(
                versionCode = versionCodeFromTag(tagName),
                versionName = tagName.ifBlank { "latest" },
                apkUrl = apkUrl,
                changelog = changelog
            )
        }
    }

    private fun versionCodeFromTag(tag: String): Int {
        // Konwertuje "1.2.3" -> 10203 (zgodne z build-apk.yml)
        val nums = tag.split(".").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val major = nums.getOrElse(0) { 0 }
        val minor = nums.getOrElse(1) { 0 }
        val patch = nums.getOrElse(2) { 0 }
        return major * 10000 + minor * 100 + patch
    }

    suspend fun downloadApk(
        update: UpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "homepanel-${update.versionCode}.apk")
            if (outFile.exists()) outFile.delete()

            val req = Request.Builder()
                .url(update.apkUrl)
                .header("User-Agent", "HomePanel-Android")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Błąd pobierania APK (HTTP ${resp.code})")
                val body = resp.body ?: error("Pusta odpowiedź serwera")
                val total = body.contentLength()
                var downloaded = 0L
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0) {
                                val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }
            }
            onProgress(100)
            outFile
        }
    }

    fun installApk(apkFile: File, preferSilent: Boolean): Result<String> {
        return runCatching {
            if (preferSilent && isDeviceOwner()) {
                installSilentlyWithPackageInstaller(apkFile)
                "Rozpoczęto cichą instalację aktualizacji — panel zrestartuje się sam."
            } else {
                if (!canInstallPackages()) {
                    openUnknownSourcesSettings()
                    error("Przyznaj zgodę „Instaluj nieznane aplikacje” dla HomePanel i spróbuj ponownie.")
                }
                launchStandardInstaller(apkFile)
                "Otwarto systemowy instalator Android."
            }
        }
    }

    private fun launchStandardInstaller(apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }

    private fun installSilentlyWithPackageInstaller(apkFile: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val sessionId = installer.createSession(params)
        val session = installer.openSession(sessionId)

        session.openWrite("homepanel_update.apk", 0, apkFile.length()).use { out ->
            FileInputStream(apkFile).use { input ->
                input.copyTo(out)
            }
            session.fsync(out)
        }

        val statusIntent = Intent(context, InstallStatusReceiver::class.java)
        val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val statusPending = PendingIntent.getBroadcast(context, sessionId, statusIntent, pendingFlags)
        session.commit(statusPending.intentSender)
        session.close()
    }
}

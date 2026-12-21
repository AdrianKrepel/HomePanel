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
import pl.homepanel.app.data.HomeAssistantClient
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String = "",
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
 * Utwardzony moduł automatycznej aktualizacji dla Android 10+:
 *  - Wymusza HTTPS dla źródeł spoza sieci prywatnej (LAN/RFC1918)
 *  - Weryfikuje sumę kontrolną SHA-256 (jeśli podana w version.json)
 *  - Weryfikuje zgodność certyfikatu podpisu APK przed uruchomieniem instalacji
 *  - Sprząta stare pobrane pliki APK z katalogu cache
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
            val info = getPackageInfoCompat(context.packageName, 0)
            info.longVersionCode.toInt() to (info.versionName ?: "1.0.0")
        }.getOrDefault(1 to "1.0.0")
    }

    fun cleanupOldApks() {
        runCatching {
            val dir = File(context.cacheDir, "updates")
            if (dir.exists()) {
                dir.listFiles()?.filter { it.name.endsWith(".apk") }?.forEach { it.delete() }
            }
        }
    }

    fun isDeviceOwner(): Boolean {
        return runCatching {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            dpm.isDeviceOwnerApp(context.packageName)
        }.getOrDefault(false)
    }

    fun canInstallPackages(): Boolean {
        return runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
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
            if (feed.isEmpty()) error("Podaj adres version.json lub repozytorium GitHub (np. AdrianKrepel/HomePanel).")

            val (curCode, _) = currentVersionInfo()
            val candidate = when {
                isGithubShorthand(feed) -> fetchFromGithubReleases("https://api.github.com/repos/$feed/releases/latest")
                feed.contains("api.github.com/repos/") -> {
                    ensureSafeUrl(feed)
                    fetchFromGithubReleases(feed)
                }
                else -> {
                    ensureSafeUrl(feed)
                    fetchFromVersionJson(feed)
                }
            }

            if (candidate != null && candidate.versionCode > curCode) candidate else null
        }
    }

    private fun isGithubShorthand(input: String): Boolean {
        return !input.startsWith("http://", ignoreCase = true) &&
            !input.startsWith("https://", ignoreCase = true) &&
            input.matches(Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$"))
    }

    private fun ensureSafeUrl(url: String) {
        val isHttps = url.startsWith("https://", ignoreCase = true)
        val isHttpLan = url.startsWith("http://", ignoreCase = true) && HomeAssistantClient.isPrivateLanUrl(url)
        if (!isHttps && !isHttpLan) {
            error("Dla bezpieczeństwa aktualizacje spoza sieci lokalnej muszą używać HTTPS.")
        }
    }

    private fun fetchFromVersionJson(url: String): UpdateInfo? {
        ensureSafeUrl(url)
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}: nie można pobrać $url")
            val obj = JSONObject(resp.body?.string().orEmpty())
            val apkUrl = obj.optString("apkUrl").trim()
            if (apkUrl.isEmpty()) error("Brak pola 'apkUrl' w pliku version.json")
            ensureSafeUrl(apkUrl)
            UpdateInfo(
                versionCode = obj.optInt("versionCode", 0),
                versionName = obj.optString("versionName", "nowa"),
                apkUrl = apkUrl,
                sha256 = obj.optString("sha256", "").trim().lowercase(),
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
                if (name.endsWith(".apk", ignoreCase = true) && apkUrl.isEmpty()) apkUrl = dl
                else if (name.equals("version.json", ignoreCase = true)) versionJsonUrl = dl
            }

            if (versionJsonUrl.isNotEmpty()) {
                return@use fetchFromVersionJson(versionJsonUrl)
            }

            if (apkUrl.isEmpty()) error("Brak pliku .apk w najnowszym GitHub Release.")
            ensureSafeUrl(apkUrl)
            UpdateInfo(
                versionCode = versionCodeFromTag(tagName),
                versionName = tagName.ifBlank { "latest" },
                apkUrl = apkUrl,
                changelog = changelog
            )
        }
    }

    private fun versionCodeFromTag(tag: String): Int {
        val nums = tag.split(".").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        return nums.getOrElse(0) { 0 } * 10000 + nums.getOrElse(1) { 0 } * 100 + nums.getOrElse(2) { 0 }
    }

    suspend fun downloadApk(
        update: UpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            ensureSafeUrl(update.apkUrl)
            cleanupOldApks()
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "homepanel-${update.versionCode}.apk")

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

            // Weryfikacja sumy SHA-256 (jeśli udostępniona w version.json)
            if (update.sha256.isNotBlank()) {
                val actual = sha256Hex(outFile)
                if (!actual.equals(update.sha256, ignoreCase = true)) {
                    outFile.delete()
                    error("Suma SHA-256 pobranego APK nie zgadza się! Plik został usunięty.")
                }
            }

            // Weryfikacja zgodności podpisu APK przed uruchomieniem instalacji
            verifySigningCertMatches(outFile)

            onProgress(100)
            outFile
        }
    }

    private fun verifySigningCertMatches(apkFile: File) {
        val flag = PackageManager.GET_SIGNING_CERTIFICATES
        val installedInfo = getPackageInfoCompat(context.packageName, flag)
        val archiveInfo = getArchivePackageInfoCompat(apkFile.absolutePath, flag)
            ?: error("Pobrany plik nie jest poprawnym pakietem APK.")

        if (archiveInfo.packageName != context.packageName) {
            apkFile.delete()
            error("Pobrany APK ma inną nazwę pakietu (${archiveInfo.packageName}).")
        }

        val curSigs = installedInfo.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
        val newSigs = archiveInfo.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet().orEmpty()
        if (curSigs.isNotEmpty() && newSigs.isNotEmpty() && curSigs != newSigs) {
            apkFile.delete()
            error("Podpis nowego APK nie zgadza się z zainstalowaną aplikacją (użyj tego samego keystore!).")
        }
    }

    private fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val r = input.read(buf)
                if (r <= 0) break
                md.update(buf, 0, r)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun getPackageInfoCompat(pkg: String, flags: Int): android.content.pm.PackageInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            context.packageManager.getPackageInfo(pkg, flags)
        }
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfoCompat(path: String, flags: Int): android.content.pm.PackageInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            context.packageManager.getPackageArchiveInfo(path, flags)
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
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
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
            FileInputStream(apkFile).use { input -> input.copyTo(out) }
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

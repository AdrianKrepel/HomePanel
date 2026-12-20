package pl.homepanel.app.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import pl.homepanel.app.MainActivity
import pl.homepanel.app.kiosk.KeepAliveService

/**
 * Automatycznie uruchamia ponownie usługę tła i główny pulpit po zakończeniu
 * samoczynnej aktualizacji aplikacji (MY_PACKAGE_REPLACED).
 */
class UpdateReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        Log.i("UpdateReplacedReceiver", "Aplikacja została zaktualizowana — restartuję panel.")

        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, KeepAliveService::class.java)
            )
        }
        runCatching {
            val launch = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(launch)
        }
    }
}

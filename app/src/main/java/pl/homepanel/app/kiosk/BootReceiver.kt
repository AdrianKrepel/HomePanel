package pl.homepanel.app.kiosk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import pl.homepanel.app.MainActivity
import pl.homepanel.app.data.SettingsStore

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            val settings = SettingsStore(context).loadSettings()
            if (!settings.kioskAutoStartOnBoot) return

            runCatching {
                val serviceIntent = Intent(context, KeepAliveService::class.java)
                ContextCompat.startForegroundService(context, serviceIntent)
            }

            runCatching {
                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                context.startActivity(launchIntent)
            }
        }
    }
}

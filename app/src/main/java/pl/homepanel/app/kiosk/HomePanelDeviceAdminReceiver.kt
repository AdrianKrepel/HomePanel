package pl.homepanel.app.kiosk

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Opcjonalny Device Admin Receiver dla pełnego trybu kiosku (Lock Task Mode).
 * Aktywacja przez ADB:
 *   adb shell dpm set-device-owner pl.homepanel.app/.kiosk.HomePanelDeviceAdminReceiver
 */
class HomePanelDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Log.i("HomePanelAdmin", "Device Admin włączony")
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        Log.i("HomePanelAdmin", "Device Admin wyłączony")
    }
}

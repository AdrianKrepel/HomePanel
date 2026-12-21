package pl.homepanel.app.sensors

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.BatteryManager
import pl.homepanel.app.data.TabletHealth

/**
 * Odczytuje stan baterii, ładowania, temperaturę akumulatora oraz sygnał Wi-Fi tabletu.
 * Przydatne przy tablecie ściennym (ochrona baterii 20–80% przez automatyzację w HA).
 */
class BatteryMonitor(private val context: Context) {

    @Suppress("DEPRECATION")
    fun readHealth(): TabletHealth {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 260) ?: 260
        val tempC = tempTenths / 10f

        var ssid = "—"
        var rssi: Int? = null
        runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val info = wm.connectionInfo
            if (info != null) {
                rssi = info.rssi.takeIf { it > -127 }
                val raw = info.ssid?.removePrefix("\"")?.removeSuffix("\"")
                if (!raw.isNullOrBlank() && raw != "<unknown ssid>") {
                    ssid = raw
                }
            }
        }

        return TabletHealth(
            batteryPercent = pct.coerceIn(0, 100),
            isCharging = isCharging,
            temperatureCelsius = tempC,
            wifiSsid = ssid,
            wifiRssiDbm = rssi
        )
    }
}

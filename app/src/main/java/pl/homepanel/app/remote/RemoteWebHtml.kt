package pl.homepanel.app.remote

import android.content.Context

object RemoteWebHtml {
    @Volatile
    private var cachedBytes: ByteArray? = null

    fun loadBytes(context: Context): ByteArray {
        cachedBytes?.let { return it }
        val bytes = context.applicationContext.assets
            .open("remote_panel.html")
            .use { it.readBytes() }
        cachedBytes = bytes
        return bytes
    }
}

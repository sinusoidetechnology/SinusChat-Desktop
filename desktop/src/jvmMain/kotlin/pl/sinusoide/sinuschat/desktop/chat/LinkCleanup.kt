package pl.sinusoide.sinuschat.desktop.chat

import pl.sinusoide.sinuschat.link.LinkTrackers
import java.net.HttpURLConnection
import java.net.URI

object LinkCleanup {

    fun resolve(url: String): String? {
        if (!LinkTrackers.isShort(url)) return null
        return runCatching {
            val conn = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                instanceFollowRedirects = false
                connectTimeout = 8_000
                readTimeout = 8_000
                useCaches = false
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            try {
                conn.responseCode
                LinkTrackers.acceptRedirect(conn.getHeaderField("Location"))
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    fun clean(text: String): String =
        LinkTrackers.clean(text, if (LinkTrackers.needsNetwork(text)) ::resolve else null)
}

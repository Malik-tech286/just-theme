package dev.multix.tvhome.core

import dev.multix.tvhome.BuildConfig
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/** Minimal GET client. Always called from the background thread. */
object Http {
    val userAgent = "${BuildConfig.BRAND}/${BuildConfig.VERSION_NAME} (Android TV launcher)"

    class Response(val code: Int, val body: String?)

    /**
     * After a failure on one host, requests to that host only are skipped for a
     * while, so an offline box never stalls the background thread on DNS or
     * connects while the other hosts keep working.
     */
    private val offlineUntil = ConcurrentHashMap<String, Long>()
    private const val BACKOFF_MS = 5 * 60_000L

    private fun hostOf(url: String): String = try {
        URL(url).host ?: url
    } catch (e: Exception) {
        url
    }

    private fun paused(host: String): Boolean = System.currentTimeMillis() < (offlineUntil[host] ?: 0L)

    private fun markOffline(host: String) {
        offlineUntil[host] = System.currentTimeMillis() + BACKOFF_MS
    }

    /** Opens a stream for a raw download, with the same per-host backoff as [get]. */
    fun openStream(url: String, timeoutMs: Int = 8000): InputStream? {
        val host = hostOf(url)
        if (paused(host)) return null
        return try {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("User-Agent", userAgent)
            conn.inputStream
        } catch (e: Exception) {
            markOffline(host)
            Bg.warn("download failed: ${e.javaClass.simpleName}; $host paused for 5 minutes")
            null
        }
    }

    fun get(url: String, timeoutMs: Int = 8000): Response {
        val host = hostOf(url)
        if (paused(host)) return Response(-1, null)
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("User-Agent", userAgent)
            conn.setRequestProperty("Accept", "application/json")
            val code = conn.responseCode
            val body = if (code in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else null
            Response(code, body)
        } catch (e: Exception) {
            markOffline(host)
            Bg.warn("GET failed: ${e.javaClass.simpleName}; $host paused for 5 minutes")
            Response(-1, null)
        } finally {
            conn?.disconnect()
        }
    }

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
}

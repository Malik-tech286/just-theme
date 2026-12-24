package dev.multix.tvhome.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import java.net.HttpURLConnection
import java.net.URL

/**
 * How the box is connected and how fast it really is. Everything here is what
 * Android reports without extra permissions. The speed figures come from short
 * downloads and uploads to Cloudflare's public endpoint, so they are estimates
 * and nothing more; when a test fails it says so instead of showing a made up
 * number.
 */
object NetInfo {
    const val NONE = 0
    const val WIFI = 1
    const val CABLE = 2
    const val MOBILE = 3

    /** The three numbers the quick test shows. A null is a step that did not go through. */
    class Result(val down: Double?, val up: Double?, val pingMs: Int?)

    class Link(
        val transport: Int,
        /** 0 to 4, from the Wi-Fi signal; a cable is always four. */
        val bars: Int,
        val rssi: Int?,
        val downKbps: Int,
        val upKbps: Int,
        val online: Boolean,
    )

    fun link(ctx: Context): Link {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val caps = try {
            cm?.getNetworkCapabilities(cm.activeNetwork)
        } catch (e: Exception) {
            null
        } ?: return Link(NONE, 0, null, 0, 0, false)
        val online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> CABLE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> MOBILE
            else -> NONE
        }
        var rssi: Int? = null
        if (transport == WIFI) {
            rssi = try {
                @Suppress("DEPRECATION")
                val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                @Suppress("DEPRECATION")
                wm?.connectionInfo?.rssi?.takeIf { it != -127 && it != 0 }
            } catch (e: Exception) {
                null
            }
        }
        val bars = when (transport) {
            CABLE -> 4
            WIFI -> when {
                rssi == null -> 3
                rssi >= -55 -> 4
                rssi >= -67 -> 3
                rssi >= -78 -> 2
                else -> 1
            }
            MOBILE -> 2
            else -> 0
        }
        return Link(transport, bars, rssi, caps.linkDownstreamBandwidthKbps, caps.linkUpstreamBandwidthKbps, online)
    }

    /**
     * Megabits per second over at most three megabytes, and at most six seconds.
     * Called by the speed test and by the small probe behind the home screen figure.
     */
    fun speedTest(bytes: Int = 3_000_000, maxMs: Long = 6000): Double? {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL("https://speed.cloudflare.com/__down?bytes=$bytes").openConnection() as HttpURLConnection
            conn.connectTimeout = 6000
            conn.readTimeout = 10000
            conn.setRequestProperty("User-Agent", Http.userAgent)
            val start = System.currentTimeMillis()
            val buf = ByteArray(64 * 1024)
            var total = 0L
            conn.inputStream.use { input ->
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (System.currentTimeMillis() - start > maxMs) break
                }
            }
            val ms = (System.currentTimeMillis() - start).coerceAtLeast(1)
            val floor = if (bytes < 1_000_000) 80_000 else 200_000
            if (total < floor) null else (total * 8.0 / 1_000_000.0) / (ms / 1000.0)
        } catch (e: Exception) {
            Bg.warn("speed test failed: ${e.javaClass.simpleName}")
            null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * A quarter of a megabyte, so the figure on the home screen can keep itself fresh
     * without eating the connection. The caller decides how often.
     */
    fun probe(): Double? = speedTest(bytes = 250_000, maxMs = 4000)

    /** Download, upload and latency, in that order, on the calling thread. */
    fun quickTest(): Result = Result(speedTest(), upload(), ping())

    /** Three small requests, keeping the fastest round trip. */
    private fun ping(): Int? {
        var best: Int? = null
        for (i in 0 until 3) {
            var conn: HttpURLConnection? = null
            try {
                val t0 = System.currentTimeMillis()
                conn = URL("https://speed.cloudflare.com/__down?bytes=0").openConnection() as HttpURLConnection
                conn.connectTimeout = 4000
                conn.readTimeout = 4000
                conn.setRequestProperty("User-Agent", Http.userAgent)
                conn.responseCode
                val ms = (System.currentTimeMillis() - t0).toInt()
                if (best == null || ms < best) best = ms
            } catch (e: Exception) {
                Bg.warn("ping failed: ${e.javaClass.simpleName}")
            } finally {
                conn?.disconnect()
            }
        }
        return best
    }

    /** One megabyte up, and at most eight seconds of it. */
    private fun upload(): Double? {
        var conn: HttpURLConnection? = null
        return try {
            val body = ByteArray(1_000_000)
            conn = URL("https://speed.cloudflare.com/__up").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 6000
            conn.readTimeout = 12000
            conn.setFixedLengthStreamingMode(body.size)
            conn.setRequestProperty("User-Agent", Http.userAgent)
            conn.setRequestProperty("Content-Type", "application/octet-stream")
            val t0 = System.currentTimeMillis()
            conn.outputStream.use { it.write(body) }
            conn.responseCode
            val ms = (System.currentTimeMillis() - t0).coerceAtLeast(1)
            (body.size * 8.0 / 1_000_000.0) / (ms / 1000.0)
        } catch (e: Exception) {
            Bg.warn("upload test failed: ${e.javaClass.simpleName}")
            null
        } finally {
            conn?.disconnect()
        }
    }
}

package dev.multix.tvhome.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import java.net.HttpURLConnection
import java.net.URL

/**
 * How the box is connected and how fast it really is. Everything here is what
 * Android reports without extra permissions. The speed test is a short download
 * from Cloudflare's public endpoint, so the number is an estimate and nothing
 * more; when it fails it says so instead of showing a made up figure.
 */
object NetInfo {
    const val NONE = 0
    const val WIFI = 1
    const val CABLE = 2
    const val MOBILE = 3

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
     * Only ever called when the user taps the row; the result is cached in
     * [Prefs] so opening the panel later costs no traffic at all.
     */
    fun speedTest(): Double? {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL("https://speed.cloudflare.com/__down?bytes=3000000").openConnection() as HttpURLConnection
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
                    if (System.currentTimeMillis() - start > 6000) break
                }
            }
            val ms = (System.currentTimeMillis() - start).coerceAtLeast(1)
            if (total < 200_000) null else (total * 8.0 / 1_000_000.0) / (ms / 1000.0)
        } catch (e: Exception) {
            Bg.warn("speed test failed: ${e.javaClass.simpleName}")
            null
        } finally {
            conn?.disconnect()
        }
    }
}

package dev.multix.tvhome.core

import android.app.ActivityManager
import android.content.Context
import java.io.File

/**
 * A whole-box CPU and memory reading. /proc/stat is world readable, so the CPU
 * figure is the real system one; the memory figure is the same pair of numbers
 * Android shows in its own settings.
 */
object Stats {
    @Volatile var cpu = 0
    @Volatile var ram = 0

    private var lastTotal = 0L
    private var lastIdle = 0L

    fun sample(ctx: Context) {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        try {
            am.getMemoryInfo(mi)
            ram = if (mi.totalMem > 0) (((mi.totalMem - mi.availMem) * 100) / mi.totalMem).toInt().coerceIn(0, 100) else 0
        } catch (e: Exception) {
        }
        val parts = try {
            File("/proc/stat").readLines().firstOrNull()
        } catch (e: Exception) {
            null
        } ?: return
        val v = parts.trim().split(" ").filter { it.isNotEmpty() }.drop(1).mapNotNull { it.toLongOrNull() }
        if (v.size < 4) return
        val idle = v[3] + (v.getOrNull(4) ?: 0L)
        val total = v.sum()
        val had = lastTotal > 0
        val dt = total - lastTotal
        val di = idle - lastIdle
        lastTotal = total
        lastIdle = idle
        // The first reading has nothing to compare with, so it only primes the counter.
        if (had && dt > 0) cpu = (((dt - di) * 100) / dt).toInt().coerceIn(0, 100)
    }
}

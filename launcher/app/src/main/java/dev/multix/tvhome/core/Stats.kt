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
        // One line, parsed in place: no readLines, no split and no lists, because this
        // runs on a timer on a box with 2 GB of RAM.
        val line = try {
            File("/proc/stat").bufferedReader().use { it.readLine() }
        } catch (e: Exception) {
            null
        } ?: return
        var i = line.indexOf(' ')
        if (i < 0) return
        var field = 0
        var total = 0L
        var idle = 0L
        while (i < line.length) {
            while (i < line.length && line[i] == ' ') i++
            val start = i
            while (i < line.length && line[i] != ' ') i++
            if (i > start) {
                val value = line.substring(start, i).toLongOrNull() ?: 0L
                total += value
                // idle and iowait, the two fields that count as time not spent working
                if (field == 3 || field == 4) idle += value
                field++
            }
        }
        if (field < 4) return
        val had = lastTotal > 0
        val dt = total - lastTotal
        val di = idle - lastIdle
        lastTotal = total
        lastIdle = idle
        // The first reading has nothing to compare with, so it only primes the counter.
        if (had && dt > 0) cpu = (((dt - di) * 100) / dt).toInt().coerceIn(0, 100)
    }
}

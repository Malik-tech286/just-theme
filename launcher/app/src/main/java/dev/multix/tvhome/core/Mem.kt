package dev.multix.tvhome.core

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Environment
import android.os.StatFs
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Per app memory, in kilobytes.
 *
 * Two ways in: `dumpsys meminfo` when the DUMP permission was granted over adb
 * (every process, PSS), and otherwise the ActivityManager list, which on
 * Android 10 without root only shows this app's own processes. The totals are
 * always exact, from /proc/meminfo.
 *
 * Nothing is cached here; every call reads the system again and belongs on the
 * background thread.
 */
object Mem {
    /** Where the numbers came from. */
    const val FROM_DUMP = "dump"
    const val FROM_LIMITED = "limited"

    class App(val pkg: String, val label: String, val pssKb: Long, val procs: Int, val system: Boolean)

    class Snapshot(
        val totalKb: Long,
        val availKb: Long,
        val low: Boolean,
        val apps: List<App>,
        val source: String,
    ) {
        val usedKb: Long get() = (totalKb - availKb).coerceAtLeast(0)
        val full: Boolean get() = source != FROM_LIMITED
    }

    fun snapshot(ctx: Context): Snapshot {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val proc = meminfo()
        val total = (proc?.first ?: (mi.totalMem / 1024)).coerceAtLeast(1)
        val avail = proc?.second ?: (mi.availMem / 1024)
        val dumped = dump(ctx)
        if (dumped != null) return Snapshot(total, avail, mi.lowMemory, fromDump(ctx, dumped), FROM_DUMP)
        return Snapshot(total, avail, mi.lowMemory, fromManager(ctx, am), FROM_LIMITED)
    }

    fun availKb(ctx: Context): Long = meminfo()?.second
        ?: ((ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager)
            .let { am -> ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem / 1024 })

    fun hasDump(ctx: Context): Boolean =
        ctx.checkSelfPermission("android.permission.DUMP") == PackageManager.PERMISSION_GRANTED

    /** Total and available memory from /proc/meminfo, which is world readable. */
    private fun meminfo(): Pair<Long, Long>? = try {
        var total = 0L
        var avail = 0L
        for (line in File("/proc/meminfo").readLines()) {
            val parts = line.trim().split(" ").filter { it.isNotEmpty() }
            if (parts.size < 2) continue
            val kb = parts[1].toLongOrNull() ?: continue
            when (parts[0]) {
                "MemTotal:" -> total = kb
                "MemAvailable:" -> avail = kb
            }
        }
        if (total > 0) total to avail else null
    } catch (e: Exception) {
        null
    }

    /** Every process with its PSS, summed per package. Needs the DUMP permission; null without it. */
    private fun dump(ctx: Context): String? {
        if (!hasDump(ctx)) return null
        return try {
            val p = ProcessBuilder("/system/bin/dumpsys", "meminfo").redirectErrorStream(true).start()
            val text = p.inputStream.bufferedReader().use { r ->
                val sb = StringBuilder()
                val buf = CharArray(8192)
                while (sb.length < 1024 * 1024) {
                    val n = r.read(buf)
                    if (n < 0) break
                    sb.append(buf, 0, n)
                }
                sb.toString()
            }
            p.waitFor(3, TimeUnit.SECONDS)
            p.destroy()
            if (text.contains("Total PSS by process")) text else null
        } catch (e: Exception) {
            null
        }
    }

    private val procRe = Regex("""^\s*([\d,]+)K:\s+(\S+)\s+\(pid\s+(\d+)""")

    private fun fromDump(ctx: Context, text: String): List<App> {
        val sums = LinkedHashMap<String, LongArray>()
        var inside = false
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("Total PSS by process")) { inside = true; continue }
            if (inside && (line.startsWith("Total PSS by OOM") || line.startsWith("Total PSS by category") ||
                    line.startsWith("Total RAM"))) break
            if (!inside) continue
            val m = procRe.find(raw) ?: continue
            val kb = m.groupValues[1].replace(",", "").toLongOrNull() ?: continue
            val pkg = m.groupValues[2].substringBefore(':')
            val cell = sums.getOrPut(pkg) { LongArray(2) }
            cell[0] += kb
            cell[1]++
        }
        return build(ctx, sums)
    }

    private fun fromManager(ctx: Context, am: ActivityManager): List<App> {
        val pids = LinkedHashMap<Int, String>()
        try {
            @Suppress("DEPRECATION")
            for (p in am.runningAppProcesses.orEmpty()) if (p.processName != null) pids[p.pid] = p.processName
        } catch (e: Exception) {
        }
        try {
            @Suppress("DEPRECATION")
            for (s in am.getRunningServices(Int.MAX_VALUE).orEmpty()) {
                if (s.pid > 0 && s.process != null) pids[s.pid] = s.process
            }
        } catch (e: Exception) {
        }
        val sums = LinkedHashMap<String, LongArray>()
        for ((pid, name) in pids) {
            val pkg = name.substringBefore(':')
            val kb = try {
                am.getProcessMemoryInfo(intArrayOf(pid))?.firstOrNull()?.totalPss?.toLong() ?: 0L
            } catch (e: Exception) {
                0L
            }
            val cell = sums.getOrPut(pkg) { LongArray(2) }
            cell[0] += kb
            cell[1]++
        }
        return build(ctx, sums)
    }

    private fun build(ctx: Context, sums: Map<String, LongArray>): List<App> {
        val pm = ctx.packageManager
        val out = ArrayList<App>(sums.size)
        for ((pkg, cell) in sums) {
            out.add(App(pkg, label(ctx, pm, pkg), cell[0], cell[1].toInt(), isSystem(pm, pkg)))
        }
        out.sortByDescending { it.pssKb }
        return out
    }

    fun label(ctx: Context, pm: PackageManager, pkg: String): String {
        dev.multix.tvhome.apps.Friendly.name(pkg)?.let { return it }
        return try {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().ifEmpty { pkg }
        } catch (e: Exception) {
            pkg
        }
    }

    private fun isSystem(pm: PackageManager, pkg: String): Boolean = try {
        (pm.getApplicationInfo(pkg, 0).flags and ApplicationInfo.FLAG_SYSTEM) != 0
    } catch (e: Exception) {
        false
    }

    /** A size for the screen: gigabytes above one, megabytes below. */
    fun sizeText(ctx: Context, kb: Long): String {
        val gb = kb / 1048576.0
        return if (gb >= 1.0) ctx.getString(dev.multix.tvhome.R.string.sz_gb, String.format(java.util.Locale.US, "%.1f", gb))
        else ctx.getString(dev.multix.tvhome.R.string.sz_mb, Math.round(kb / 1024.0).toString())
    }

    /**
     * Asks the system to close the background processes of every app in [pkgs]
     * except [keep]. A normal app may only ask; the system decides, and it never
     * touches an app that is in front. Returns how many apps were asked.
     */
    fun closeBackground(ctx: Context, pkgs: Collection<String>, keep: Set<String>): Int {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        var n = 0
        for (pkg in pkgs) {
            if (pkg in keep || pkg == ctx.packageName) continue
            try {
                am.killBackgroundProcesses(pkg)
                n++
            } catch (e: Exception) {
            }
        }
        return n
    }

    /** Empties this app's own cache. Nothing else can be cleared without system privileges. */
    fun trimCache(ctx: Context): Long {
        fun size(f: File): Long = if (f.isFile) f.length() else (f.listFiles()?.sumOf { size(it) } ?: 0L)
        fun wipe(f: File) {
            if (f.isDirectory) f.listFiles()?.forEach { wipe(it) }
            f.delete()
        }
        var freed = 0L
        for (dir in listOf(ctx.cacheDir, ctx.externalCacheDir)) {
            if (dir == null || !dir.exists()) continue
            freed += size(dir)
            try {
                dir.listFiles()?.forEach { wipe(it) }
            } catch (e: Exception) {
            }
        }
        return freed
    }

    /** Free and total space on the data partition. */
    fun storage(): Pair<Long, Long> = try {
        val st = StatFs(Environment.getDataDirectory().path)
        st.availableBytes to st.totalBytes
    } catch (e: Exception) {
        0L to 0L
    }
}

/** The box's own IPv4 address, for adb over the network. */
object Net {
    fun localIp(): String? = try {
        java.net.NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { !it.isLoopbackAddress && it is java.net.Inet4Address }
            ?.hostAddress
    } catch (e: Exception) {
        null
    }
}

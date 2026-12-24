package dev.multix.tvhome.core

import dev.multix.tvhome.R
import java.util.Calendar

/**
 * Prayer times worked out on the box, no network: Umm al-Qura angles (Fajr
 * 18.5 degrees, Isha 90 minutes after Maghrib) and the Shafi Asr rule, for
 * Dammam. The same arithmetic the prayer sites use, a few dozen lines of it.
 */
object Prayer {
    /** Fajr, Dhuhr, Asr, Maghrib, Isha. */
    val NAMES = intArrayOf(R.string.p_name_fajr, R.string.p_name_dhuhr, R.string.p_name_asr,
        R.string.p_name_maghrib, R.string.p_name_isha)

    private const val LAT = 26.4207
    private const val LON = 50.0888
    private const val TZ = 3.0
    private const val FAJR_ANGLE = 18.5
    private const val ISHA_MINUTES = 90.0
    private const val SUNRISE_ANGLE = 0.833

    private fun dtr(d: Double) = Math.toRadians(d)
    private fun rtd(r: Double) = Math.toDegrees(r)
    private fun sinD(d: Double) = Math.sin(dtr(d))
    private fun cosD(d: Double) = Math.cos(dtr(d))
    private fun tanD(d: Double) = Math.tan(dtr(d))

    private fun fixAngle(a: Double): Double {
        val x = a - 360.0 * Math.floor(a / 360.0)
        return x
    }

    private fun fixHour(h: Double): Double {
        val x = h - 24.0 * Math.floor(h / 24.0)
        return x
    }

    private fun julian(y: Int, m: Int, d: Int): Double {
        var yy = y
        var mm = m
        if (mm <= 2) { yy -= 1; mm += 12 }
        val a = Math.floor(yy / 100.0)
        val b = 2 - a + Math.floor(a / 4.0)
        return Math.floor(365.25 * (yy + 4716)) + Math.floor(30.6001 * (mm + 1)) + d + b - 1524.5
    }

    /** Sun declination and equation of time for a Julian day. */
    private fun sun(jd: Double): DoubleArray {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinD(g) + 0.020 * sinD(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = fixHour(rtd(Math.atan2(cosD(e) * sinD(l), cosD(l))) / 15.0)
        val decl = rtd(Math.asin(sinD(e) * sinD(l)))
        val eq = q / 15.0 - ra
        return doubleArrayOf(decl, eq)
    }

    /** Fajr, Dhuhr, Asr, Maghrib, Isha as local hours for that day. */
    fun times(day: Calendar): DoubleArray {
        val jd = julian(day.get(Calendar.YEAR), day.get(Calendar.MONTH) + 1, day.get(Calendar.DAY_OF_MONTH)) -
            LON / (15.0 * 24.0)
        val s = sun(jd)
        val decl = s[0]
        val eq = s[1]
        val noon = 12.0 + TZ - LON / 15.0 - eq
        fun t(angle: Double): Double {
            val c = (-sinD(angle) - sinD(decl) * sinD(LAT)) / (cosD(decl) * cosD(LAT))
            if (c > 1.0 || c < -1.0) return Double.NaN
            return rtd(Math.acos(c)) / 15.0
        }
        val fajr = noon - t(FAJR_ANGLE)
        val sunrise = noon - t(SUNRISE_ANGLE)
        val sunset = noon + t(SUNRISE_ANGLE)
        // Asr is a height, not a depression: the shadow of a thing is its height plus the noon shadow,
        // which in this formula is the same angle handed over negated. Positive here put Asr hours late.
        val shadow = 1.0 + tanD(Math.abs(LAT - decl))
        val asrAngle = rtd(Math.atan(1.0 / shadow))
        val asr = noon + t(-asrAngle)
        val maghrib = sunset
        val isha = maghrib + ISHA_MINUTES / 60.0
        // The customary extra minute so Dhuhr is never announced a moment before the sun turns.
        val dhuhr = noon + 1.0 / 60.0
        return doubleArrayOf(fajr, dhuhr, asr, maghrib, isha, sunrise)
    }

    /** Index into [NAMES] of the next prayer and the milliseconds left to it. */
    fun next(now: Calendar): Pair<Int, Long> {
        val t = times(now)
        val hours = doubleArrayOf(t[0], t[1], t[2], t[3], t[4])
        val h = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0 + now.get(Calendar.SECOND) / 3600.0
        for (i in hours.indices) {
            if (hours[i].isNaN()) continue
            if (hours[i] > h) return i to ((hours[i] - h) * 3600000.0).toLong()
        }
        val tomorrow = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        val f = times(tomorrow)[0]
        val left = if (f.isNaN()) 0.0 else (24.0 - h + f) * 3600000.0
        return 0 to left.toLong()
    }
}

package dev.multix.tvhome.core

/**
 * Directional focus by on-screen geometry: picks the closest candidate in the direction
 * the remote asked for, so every clock, dock and card arrangement navigates the same way.
 *
 * Deliberately plain Kotlin with no Android types, so the maths can be checked by an
 * ordinary unit test on the JVM. A rectangle is four floats: left, top, right, bottom,
 * in window pixels.
 */
object Focus {
    const val LEFT = 0
    const val UP = 1
    const val RIGHT = 2
    const val DOWN = 3

    /**
     * Index of the best candidate in [dir] from [src], or null when nothing lies that way.
     * [slack] lets a candidate whose edge is slightly behind still count, which keeps two
     * views sitting on the same line from blocking each other.
     */
    fun best(src: FloatArray, candidates: List<FloatArray>, dir: Int, slack: Float): Int? {
        var bestIndex: Int? = null
        var bestScore = Float.MAX_VALUE
        for (i in candidates.indices) {
            val r = candidates[i]
            val along: Float
            val across: Float
            when (dir) {
                LEFT -> {
                    along = src[0] - r[2]
                    across = kotlin.math.abs(cy(r) - cy(src))
                }
                RIGHT -> {
                    along = r[0] - src[2]
                    across = kotlin.math.abs(cy(r) - cy(src))
                }
                UP -> {
                    along = src[1] - r[3]
                    across = kotlin.math.abs(cx(r) - cx(src))
                }
                else -> {
                    along = r[1] - src[3]
                    across = kotlin.math.abs(cx(r) - cx(src))
                }
            }
            if (along < -slack) continue
            val score = maxOf(along, 0f) + across * 0.6f
            if (score < bestScore) {
                bestScore = score
                bestIndex = i
            }
        }
        return bestIndex
    }

    private fun cx(r: FloatArray) = (r[0] + r[2]) / 2f
    private fun cy(r: FloatArray) = (r[1] + r[3]) / 2f
}

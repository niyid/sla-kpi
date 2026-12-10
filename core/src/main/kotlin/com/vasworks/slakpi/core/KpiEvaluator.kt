package com.vasworks.slakpi.core

import kotlin.math.abs
import kotlin.math.min

/** Evaluates a measured value against a [KpiTarget]. Pure, deterministic, no I/O. */
object KpiEvaluator {
    private const val EPS = 1e-9

    /**
     * Headroom = how far *inside* the limit the value sits. Negative means the target was missed.
     * This single number drives both the status and any "how close was it" UI.
     */
    fun headroom(value: Double, t: KpiTarget): Double {
        require(value.isFinite()) { "value must be finite" }
        return when (t.comparator) {
            Comparator.AT_LEAST -> value - t.target
            Comparator.AT_MOST -> t.target - value
            Comparator.EQUALS -> t.tolerance - abs(value - t.target)
            Comparator.BETWEEN -> min(value - t.target, t.upper!! - value)
        }
    }

    fun evaluate(value: Double, t: KpiTarget): KpiStatus {
        val h = headroom(value, t)
        return when {
            h < -EPS -> KpiStatus.FAIL
            h < t.warnMargin - EPS -> KpiStatus.WARN
            else -> KpiStatus.PASS
        }
    }

    fun describe(t: KpiTarget, unit: String = ""): String {
        val u = if (unit.isBlank()) "" else " $unit"
        return when (t.comparator) {
            Comparator.AT_LEAST -> "≥ ${fmt(t.target)}$u"
            Comparator.AT_MOST -> "≤ ${fmt(t.target)}$u"
            Comparator.EQUALS -> "${fmt(t.target)}$u ± ${fmt(t.tolerance)}"
            Comparator.BETWEEN -> "${fmt(t.target)} – ${fmt(t.upper!!)}$u"
        }
    }

    private fun fmt(d: Double) = if (d == Math.rint(d) && abs(d) < 1e12) d.toLong().toString() else "%.2f".format(d)
}

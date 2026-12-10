package com.vasworks.slakpi.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class KpiEvaluatorTest {
    private fun atLeast(t: Double, m: Double = 0.0) = KpiTarget(Comparator.AT_LEAST, t, warnMargin = m)

    @Test fun atLeast_pass_warn_fail() {
        val t = atLeast(90.0, 5.0)
        assertEquals(KpiStatus.PASS, KpiEvaluator.evaluate(96.0, t))
        assertEquals(KpiStatus.WARN, KpiEvaluator.evaluate(93.0, t))
        assertEquals(KpiStatus.FAIL, KpiEvaluator.evaluate(89.9, t))
    }

    @Test fun boundary_is_inclusive() {
        assertEquals(KpiStatus.PASS, KpiEvaluator.evaluate(90.0, atLeast(90.0)))
        assertEquals(KpiStatus.WARN, KpiEvaluator.evaluate(90.0, atLeast(90.0, 5.0)))
        assertEquals(KpiStatus.PASS, KpiEvaluator.evaluate(95.0, atLeast(90.0, 5.0)))
    }

    @Test fun atMost() {
        val t = KpiTarget(Comparator.AT_MOST, 4.0, warnMargin = 1.0)
        assertEquals(KpiStatus.PASS, KpiEvaluator.evaluate(2.5, t))
        assertEquals(KpiStatus.WARN, KpiEvaluator.evaluate(3.5, t))
        assertEquals(KpiStatus.FAIL, KpiEvaluator.evaluate(4.1, t))
    }

    @Test fun equals_with_tolerance() {
        val t = KpiTarget(Comparator.EQUALS, 22.0, tolerance = 2.0, warnMargin = 0.5)
        assertEquals(KpiStatus.PASS, KpiEvaluator.evaluate(22.0, t))
        assertEquals(KpiStatus.WARN, KpiEvaluator.evaluate(23.8, t))
        assertEquals(KpiStatus.WARN, KpiEvaluator.evaluate(20.0, t))   // exactly on the tolerance edge: met, but at risk
        assertEquals(KpiStatus.FAIL, KpiEvaluator.evaluate(24.1, t))
    }

    @Test fun between_uses_nearest_bound() {
        val t = KpiTarget(Comparator.BETWEEN, 18.0, upper = 26.0, warnMargin = 1.0)
        assertEquals(KpiStatus.PASS, KpiEvaluator.evaluate(22.0, t))
        assertEquals(KpiStatus.WARN, KpiEvaluator.evaluate(18.5, t))
        assertEquals(KpiStatus.WARN, KpiEvaluator.evaluate(25.5, t))
        assertEquals(KpiStatus.FAIL, KpiEvaluator.evaluate(26.2, t))
        assertEquals(KpiStatus.FAIL, KpiEvaluator.evaluate(17.0, t))
    }

    @Test fun floating_point_noise_does_not_flip_status() {
        assertEquals(KpiStatus.PASS, KpiEvaluator.evaluate(0.1 + 0.2, KpiTarget(Comparator.AT_MOST, 0.3)))
    }

    @Test fun invalid_inputs_are_rejected() {
        assertFailsWith<IllegalArgumentException> { KpiEvaluator.evaluate(Double.NaN, atLeast(1.0)) }
        assertFailsWith<IllegalArgumentException> { KpiTarget(Comparator.BETWEEN, 5.0) }
        assertFailsWith<IllegalArgumentException> { KpiTarget(Comparator.BETWEEN, 5.0, upper = 4.0) }
        assertFailsWith<IllegalArgumentException> { KpiTarget(Comparator.AT_LEAST, Double.POSITIVE_INFINITY) }
    }

    @Test fun describe_is_readable() {
        assertEquals("≥ 95 %", KpiEvaluator.describe(atLeast(95.0), "%"))
        assertEquals("18 – 26 °C", KpiEvaluator.describe(KpiTarget(Comparator.BETWEEN, 18.0, upper = 26.0), "°C"))
    }
}

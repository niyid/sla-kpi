package com.vasworks.slakpi.core

import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MeasurementValidatorTest {
    private fun input(kpi: Long? = 1, v: Double? = 90.0, notes: String? = "ok", photo: Boolean = false, sig: List<Int> = emptyList(), s: KpiStatus? = KpiStatus.PASS) =
        MeasurementInput(kpi, v, notes, photo, sig, null, s)

    @Test fun valid_input_passes() = assertTrue(MeasurementValidator.validate(input()).isValid)

    @Test fun legacy_required_fields() {
        val r = MeasurementValidator.validate(input(kpi = null, v = null, notes = "  "))
        assertEquals(setOf(Field.KPI, Field.VALUE, Field.NOTES), r.errors.keys)
    }

    @Test fun non_finite_and_out_of_range_values() {
        assertEquals(setOf(Field.VALUE), MeasurementValidator.validate(input(v = Double.NaN)).errors.keys)
        assertEquals(setOf(Field.VALUE), MeasurementValidator.validate(input(v = 1e9)).errors.keys)
    }

    @Test fun failed_kpi_requires_photo_evidence() {
        assertEquals(setOf(Field.PHOTO), MeasurementValidator.validate(input(s = KpiStatus.FAIL)).errors.keys)
        assertTrue(MeasurementValidator.validate(input(s = KpiStatus.FAIL, photo = true)).isValid)
        assertTrue(MeasurementValidator.validate(input(s = KpiStatus.FAIL), ValidationPolicy(photoRequiredOnFail = false)).isValid)
    }

    @Test fun signature_rule() {
        assertFalse(MeasurementValidator.isSignatureSufficient(emptyList()))
        assertFalse(MeasurementValidator.isSignatureSufficient(listOf(20)))
        assertTrue(MeasurementValidator.isSignatureSufficient(listOf(21)))
        assertTrue(MeasurementValidator.isSignatureSufficient(listOf(3, 3)))   // legacy wrongly rejected exactly two strokes
        val strict = ValidationPolicy(signatureRequired = true)
        assertEquals(setOf(Field.SIGNATURE), MeasurementValidator.validate(input(), strict).errors.keys)
        assertTrue(MeasurementValidator.validate(input(sig = listOf(50)), strict).isValid)
    }
}

class CsvTest {
    @Test fun quotes_commas_quotes_and_newlines() {
        assertEquals("\"a,b\"", Csv.cell("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", Csv.cell("say \"hi\""))
        assertEquals("\"l1\nl2\"", Csv.cell("l1\nl2"))
        assertEquals("", Csv.cell(null))
    }

    @Test fun neutralises_formula_injection_but_keeps_real_negative_numbers() {
        assertEquals("'=HYPERLINK(\"x\")".let { "\"" + it.replace("\"", "\"\"") + "\"" }, Csv.cell("=HYPERLINK(\"x\")"))
        assertEquals("'@SUM(A1)", Csv.cell("@SUM(A1)"))
        assertEquals("'-5", Csv.cell("-5"))          // text that merely looks numeric is neutralised
        assertEquals("-5", Csv.cell(-5))             // real numbers are untouched
        assertEquals("-2.5", Csv.cell(-2.5))
    }

    @Test fun document_uses_crlf() {
        assertEquals("a,b\r\n1,x\r\n", Csv.document(listOf("a", "b"), listOf(listOf(1, "x"))))
    }
}

class SyncPolicyTest {
    @Test fun classify() {
        assertEquals(PushOutcome.Success, SyncPolicy.classify(201))
        assertEquals(PushOutcome.Duplicate, SyncPolicy.classify(409))
        assertEquals(PushOutcome.AuthRequired, SyncPolicy.classify(401))
        assertEquals(PushOutcome.RetryLater, SyncPolicy.classify(null))
        assertEquals(PushOutcome.RetryLater, SyncPolicy.classify(503))
        assertEquals(PushOutcome.RetryLater, SyncPolicy.classify(429))
        assertEquals(PushOutcome.Rejected(422), SyncPolicy.classify(422))
        assertEquals(PushOutcome.Rejected(403), SyncPolicy.classify(403))
    }

    @Test fun backoff_grows_and_caps() {
        assertEquals(30_000, SyncPolicy.backoffMillis(0))
        assertEquals(60_000, SyncPolicy.backoffMillis(1))
        assertEquals(3_600_000, SyncPolicy.backoffMillis(20))
        assertEquals(3_600_000, SyncPolicy.backoffMillis(10_000))   // no overflow
        assertEquals(30_000, SyncPolicy.backoffMillis(-3))
    }

    @Test fun parking_threshold() {
        assertFalse(SyncPolicy.shouldPark(7)); assertTrue(SyncPolicy.shouldPark(8))
    }
}

class IncidentAndRoleTest {
    @Test fun workflow_transitions_and_roles() {
        assertTrue(IncidentWorkflow.canTransition(Role.SUPERVISOR, IncidentStatus.OPEN, IncidentStatus.ACKNOWLEDGED))
        assertTrue(IncidentWorkflow.canTransition(Role.ADMIN, IncidentStatus.RESOLVED, IncidentStatus.OPEN))
        assertFalse(IncidentWorkflow.canTransition(Role.OPERATOR, IncidentStatus.OPEN, IncidentStatus.RESOLVED))
        assertFalse(IncidentWorkflow.canTransition(Role.SUPERVISOR, IncidentStatus.CLOSED, IncidentStatus.OPEN))
        assertFalse(IncidentWorkflow.canTransition(Role.SUPERVISOR, IncidentStatus.OPEN, IncidentStatus.CLOSED))
    }

    private val t0 = Instant.parse("2026-12-09T08:00:00Z")

    @Test fun response_clock() {
        // CRITICAL respond target = 30 min
        assertEquals(IncidentSlaState.ON_TRACK, IncidentSla.responseState(Severity.CRITICAL, t0, null, t0.plus(Duration.ofMinutes(10))))
        assertEquals(IncidentSlaState.DUE_SOON, IncidentSla.responseState(Severity.CRITICAL, t0, null, t0.plus(Duration.ofMinutes(25))))
        assertEquals(IncidentSlaState.BREACHED, IncidentSla.responseState(Severity.CRITICAL, t0, null, t0.plus(Duration.ofMinutes(31))))
        assertEquals(IncidentSlaState.MET, IncidentSla.responseState(Severity.CRITICAL, t0, t0.plus(Duration.ofMinutes(20)), t0.plus(Duration.ofDays(3))))
        assertEquals(IncidentSlaState.BREACHED, IncidentSla.responseState(Severity.CRITICAL, t0, t0.plus(Duration.ofMinutes(45)), t0.plus(Duration.ofDays(3))))
    }

    @Test fun resolution_clock_by_severity() {
        assertEquals(IncidentSlaState.ON_TRACK, IncidentSla.resolutionState(Severity.LOW, t0, null, t0.plus(Duration.ofHours(24))))
        assertEquals(IncidentSlaState.BREACHED, IncidentSla.resolutionState(Severity.HIGH, t0, null, t0.plus(Duration.ofHours(9))))
    }

    @Test fun role_permissions() {
        assertTrue(Role.OPERATOR.can(Permission.MEASURE)); assertFalse(Role.OPERATOR.can(Permission.COMMENT))
        assertTrue(Role.SUPERVISOR.can(Permission.COMMENT)); assertFalse(Role.SUPERVISOR.can(Permission.MANAGE_CATALOG))
        assertTrue(Role.ADMIN.can(Permission.MANAGE_CATALOG))
        assertFalse(Role.MEMBER.can(Permission.MEASURE)); assertTrue(Role.MEMBER.can(Permission.REPORT_INCIDENT))
    }

    @Test fun role_parsing_is_defensive() {
        assertEquals(Role.SUPERVISOR, Role.parse("ROLE_SUPERVISOR"))
        assertEquals(Role.OPERATOR, Role.parse("operator"))
        assertEquals(Role.MEMBER, Role.parse("ROLE_ANONYMOUS"))
        assertEquals(Role.MEMBER, Role.parse(null))
    }
}

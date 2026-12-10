package com.vasworks.slakpi.core

import java.time.Instant

/** Roles mirror the legacy Spring Security roles (ROLE_ADMIN, ROLE_SUPERVISOR, ROLE_OPERATOR, ROLE_MEMBER). */
enum class Role { ADMIN, SUPERVISOR, OPERATOR, MEMBER;

    fun can(permission: Permission): Boolean = permission in PERMISSIONS.getValue(this)

    companion object {
        private val PERMISSIONS: Map<Role, Set<Permission>> = mapOf(
            ADMIN to Permission.values().toSet(),
            SUPERVISOR to setOf(
                Permission.VIEW, Permission.MEASURE, Permission.COMMENT, Permission.VOID_MEASUREMENT,
                Permission.REPORT_INCIDENT, Permission.RESOLVE_INCIDENT, Permission.MANAGE_SLA, Permission.EXPORT
            ),
            OPERATOR to setOf(Permission.VIEW, Permission.MEASURE, Permission.REPORT_INCIDENT),
            MEMBER to setOf(Permission.VIEW, Permission.REPORT_INCIDENT, Permission.EXPORT)
        )

        /** Unknown / missing role strings degrade to the least-privileged role rather than crashing. */
        fun parse(raw: String?): Role =
            values().firstOrNull { it.name.equals(raw?.removePrefix("ROLE_"), ignoreCase = true) } ?: MEMBER
    }
}

enum class Permission { VIEW, MEASURE, COMMENT, VOID_MEASUREMENT, REPORT_INCIDENT, RESOLVE_INCIDENT, MANAGE_SLA, MANAGE_CATALOG, EXPORT }

/** How a measured value is compared with a KPI target. */
enum class Comparator { AT_LEAST, AT_MOST, EQUALS, BETWEEN }

enum class KpiStatus { PASS, WARN, FAIL }

enum class Rag { GREEN, AMBER, RED, GREY }

enum class Severity { LOW, MEDIUM, HIGH, CRITICAL }

enum class IncidentStatus { OPEN, ACKNOWLEDGED, RESOLVED, CLOSED }

/**
 * Target definition for a KPI.
 *
 * - AT_LEAST: value >= [target]
 * - AT_MOST : value <= [target]
 * - EQUALS  : |value - [target]| <= [tolerance]
 * - BETWEEN : [target] <= value <= [upper]
 *
 * [warnMargin] is the distance *inside* the limit within which a passing value is flagged WARN (at risk).
 */
data class KpiTarget(
    val comparator: Comparator = Comparator.AT_LEAST,
    val target: Double,
    val upper: Double? = null,
    val tolerance: Double = 0.0,
    val warnMargin: Double = 0.0
) {
    init {
        require(target.isFinite()) { "target must be finite" }
        require(tolerance >= 0 && tolerance.isFinite()) { "tolerance must be >= 0" }
        require(warnMargin >= 0 && warnMargin.isFinite()) { "warnMargin must be >= 0" }
        if (comparator == Comparator.BETWEEN) {
            require(upper != null && upper.isFinite()) { "BETWEEN requires an upper bound" }
            require(upper >= target) { "upper bound must be >= lower bound" }
        }
    }
}

/** A single recorded measurement reduced to what the compliance engine needs. */
data class MeasurementPoint(
    val id: String,
    val kpiId: Long,
    val locationCode: String,
    val value: Double,
    val measuredAt: Instant,
    val status: KpiStatus,
    val voided: Boolean = false
)

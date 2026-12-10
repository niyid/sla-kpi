package com.vasworks.slakpi.core

import java.time.Duration
import java.time.Instant

/** Allowed incident state changes and the role that may perform them. */
object IncidentWorkflow {
    private val NEXT = mapOf(
        IncidentStatus.OPEN to setOf(IncidentStatus.ACKNOWLEDGED, IncidentStatus.RESOLVED),
        IncidentStatus.ACKNOWLEDGED to setOf(IncidentStatus.RESOLVED),
        IncidentStatus.RESOLVED to setOf(IncidentStatus.CLOSED, IncidentStatus.OPEN), // reopen if the fix didn't hold
        IncidentStatus.CLOSED to emptySet()
    )

    fun allowedNext(from: IncidentStatus): Set<IncidentStatus> = NEXT.getValue(from)

    fun canTransition(role: Role, from: IncidentStatus, to: IncidentStatus): Boolean =
        role.can(Permission.RESOLVE_INCIDENT) && to in allowedNext(from)
}

/** Response / resolution targets per severity for incidents. */
data class IncidentTargets(val respond: Duration, val resolve: Duration)

enum class IncidentSlaState { ON_TRACK, DUE_SOON, BREACHED, MET }

object IncidentSla {
    fun targets(s: Severity): IncidentTargets = when (s) {
        Severity.CRITICAL -> IncidentTargets(Duration.ofMinutes(30), Duration.ofHours(4))
        Severity.HIGH -> IncidentTargets(Duration.ofHours(1), Duration.ofHours(8))
        Severity.MEDIUM -> IncidentTargets(Duration.ofHours(4), Duration.ofHours(24))
        Severity.LOW -> IncidentTargets(Duration.ofHours(24), Duration.ofHours(72))
    }

    /** Response clock: stops when the incident is acknowledged (or resolved without being acknowledged). */
    fun responseState(severity: Severity, reportedAt: Instant, acknowledgedAt: Instant?, now: Instant): IncidentSlaState =
        clock(targets(severity).respond, reportedAt, acknowledgedAt, now)

    /** Resolution clock: stops when the incident is resolved. */
    fun resolutionState(severity: Severity, reportedAt: Instant, resolvedAt: Instant?, now: Instant): IncidentSlaState =
        clock(targets(severity).resolve, reportedAt, resolvedAt, now)

    private fun clock(target: Duration, start: Instant, stop: Instant?, now: Instant): IncidentSlaState {
        val deadline = start.plus(target)
        if (stop != null) return if (stop.isAfter(deadline)) IncidentSlaState.BREACHED else IncidentSlaState.MET
        val remaining = Duration.between(now, deadline)
        return when {
            remaining.isNegative -> IncidentSlaState.BREACHED
            remaining <= target.dividedBy(4) -> IncidentSlaState.DUE_SOON
            else -> IncidentSlaState.ON_TRACK
        }
    }
}

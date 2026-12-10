package com.vasworks.slakpi.core

import kotlin.math.min
import kotlin.math.pow

sealed interface PushOutcome {
    /** Server accepted the record. */
    object Success : PushOutcome
    /** Server already has this client-generated id: treat as success (idempotent retry). */
    object Duplicate : PushOutcome
    /** Permanent client error; retrying the same payload will never work. Needs user attention. */
    data class Rejected(val httpCode: Int) : PushOutcome
    /** Transient (network / 5xx / 429 / 408): keep queued and retry with backoff. */
    object RetryLater : PushOutcome
    /** Token expired / revoked: stop syncing until the user signs in again. */
    object AuthRequired : PushOutcome
}

object SyncPolicy {
    const val MAX_ATTEMPTS = 8

    /** @param httpCode null when the request never produced a response (offline, timeout, DNS). */
    fun classify(httpCode: Int?): PushOutcome = when (httpCode) {
        null -> PushOutcome.RetryLater
        in 200..299 -> PushOutcome.Success
        409 -> PushOutcome.Duplicate
        401 -> PushOutcome.AuthRequired
        408, 425, 429 -> PushOutcome.RetryLater
        in 400..499 -> PushOutcome.Rejected(httpCode)
        else -> PushOutcome.RetryLater
    }

    /** Exponential backoff: 30s, 60s, 120s … capped at 1h. */
    fun backoffMillis(attempt: Int, baseMs: Long = 30_000, maxMs: Long = 3_600_000): Long {
        val a = attempt.coerceIn(0, 30)
        return min(maxMs, (baseMs * 2.0.pow(a)).toLong())
    }

    /** After [MAX_ATTEMPTS] transient failures an item is parked as FAILED so it is surfaced instead of retried forever. */
    fun shouldPark(attempts: Int): Boolean = attempts >= MAX_ATTEMPTS
}

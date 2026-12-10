package com.vasworks.slakpi.server

import com.vasworks.slakpi.contract.ApiError
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

class ApiException(val status: HttpStatus, val code: String, override val message: String, val fields: Map<String, String> = emptyMap()) : RuntimeException(message)

fun invalid(message: String, fields: Map<String, String> = emptyMap()) = ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED", message, fields)

@RestControllerAdvice
class ErrorHandler {
    @ExceptionHandler(ApiException::class)
    fun api(e: ApiException) = ResponseEntity.status(e.status).body(ApiError(e.code, e.message, e.fields))

    /** Two concurrent retries of the same client-generated id: the loser hits the primary key. Idempotent → 409, which clients treat as success. */
    @ExceptionHandler(org.springframework.dao.DuplicateKeyException::class)
    fun duplicate(e: org.springframework.dao.DuplicateKeyException) = ResponseEntity.status(409).body(ApiError("DUPLICATE", "Already stored."))

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun unreadable(e: HttpMessageNotReadableException) = ResponseEntity.status(400).body(ApiError("BAD_REQUEST", "Malformed request body."))

    @ExceptionHandler(IllegalArgumentException::class)
    fun illegal(e: IllegalArgumentException) = ResponseEntity.status(422).body(ApiError("VALIDATION_FAILED", e.message ?: "Invalid value."))

    @ExceptionHandler(Exception::class)
    fun other(e: Exception): ResponseEntity<ApiError> {
        org.slf4j.LoggerFactory.getLogger(javaClass).error("Unhandled", e)        // details stay in the log, not in the response
        return ResponseEntity.status(500).body(ApiError("INTERNAL", "Something went wrong."))
    }
}

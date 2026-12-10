package com.vasworks.slakpi.core

enum class Field { KPI, VALUE, NOTES, PHOTO, SIGNATURE, EXTERNAL_SUPERVISOR }

data class ValidationPolicy(
    val notesRequired: Boolean = true,            // legacy: 'Notes' is required
    val signatureRequired: Boolean = false,
    val photoRequiredOnFail: Boolean = true,      // new: evidence for a missed target
    val maxNotesLength: Int = 4000,
    val minValue: Double = -1_000_000.0,
    val maxValue: Double = 1_000_000.0
)

data class MeasurementInput(
    val kpiId: Long?,
    val value: Double?,
    val notes: String?,
    val hasPhoto: Boolean,
    val signatureStrokePoints: List<Int>,         // number of points in each drawn stroke
    val externalSupervisor: String? = null,
    val status: KpiStatus? = null                 // evaluated status, when known
)

data class ValidationResult(val errors: Map<Field, String>) {
    val isValid: Boolean get() = errors.isEmpty()
}

object MeasurementValidator {

    /**
     * Legacy rule (jSignature): more than 2 strokes, or a single stroke of more than 20 points.
     * The legacy check rejected exactly 2 strokes, which was an oversight; two deliberate strokes count here.
     */
    fun isSignatureSufficient(strokePoints: List<Int>): Boolean =
        strokePoints.size >= 2 || (strokePoints.size == 1 && strokePoints[0] > 20)

    fun validate(input: MeasurementInput, policy: ValidationPolicy = ValidationPolicy()): ValidationResult {
        val e = linkedMapOf<Field, String>()
        if (input.kpiId == null) e[Field.KPI] = "Select the KPI being measured."
        val v = input.value
        when {
            v == null -> e[Field.VALUE] = "'Measurement' is required."
            !v.isFinite() -> e[Field.VALUE] = "Enter a valid number."
            v < policy.minValue || v > policy.maxValue -> e[Field.VALUE] = "Value is out of the allowed range."
        }
        val notes = input.notes?.trim().orEmpty()
        if (policy.notesRequired && notes.isEmpty()) e[Field.NOTES] = "'Notes' is required."
        if (notes.length > policy.maxNotesLength) e[Field.NOTES] = "Notes are too long (max ${policy.maxNotesLength} characters)."
        if (policy.signatureRequired && !isSignatureSufficient(input.signatureStrokePoints)) e[Field.SIGNATURE] = "Field inspector signature is required."
        if (policy.photoRequiredOnFail && input.status == KpiStatus.FAIL && !input.hasPhoto) e[Field.PHOTO] = "Attach a photo as evidence for a failed KPI."
        if ((input.externalSupervisor?.length ?: 0) > 120) e[Field.EXTERNAL_SUPERVISOR] = "Name is too long."
        return ValidationResult(e)
    }
}

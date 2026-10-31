package fitai.backend.core.domain.model.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.ValueObject
import java.math.BigDecimal

/** Actual measurements of a performed set; a skipped set has no such value. */
class PerformedSetValues private constructor(
    val reps: Int?,
    val weightKg: BigDecimal?,
    val durationSec: Int?,
    val distanceM: BigDecimal?,
) : ValueObject() {
    override fun equalityComponents(): List<Any?> = listOf(reps, weightKg, durationSec, distanceM)

    companion object {
        /** Reconstitute persisted values without relying on a catalog type that may have changed. */
        internal fun restore(
            reps: Int?, weightKg: BigDecimal?, durationSec: Int?, distanceM: BigDecimal?,
        ): DomainResult<PerformedSetValues> {
            if (reps != null && reps < 0 || weightKg?.signum() == -1 ||
                durationSec != null && durationSec < 0 || distanceM?.signum() == -1 ||
                listOf(reps, weightKg, durationSec, distanceM).all { it == null }
            ) return failure("actual.invalid", "Invalid stored actual values")
            return DomainResult.Success(PerformedSetValues(reps, weightKg, durationSec, distanceM))
        }

        fun create(input: SetValues, type: MeasurementType): DomainResult<PerformedSetValues> {
            if (input.outcome != SetOutcome.PERFORMED) {
                return failure("actual.not_performed", "Actual values require a performed set")
            }
            if (input.reps != null && input.reps < 0 ||
                input.weightKg?.signum() == -1 ||
                input.durationSec != null && input.durationSec < 0 ||
                input.distanceM?.signum() == -1
            ) {
                return failure("actual.negative", "Actual values must be non-negative")
            }

            val reps = input.reps != null
            val weight = input.weightKg != null
            val duration = input.durationSec != null
            val distance = input.distanceM != null
            val valid = when (type) {
                MeasurementType.REPS -> reps && !duration && !distance
                MeasurementType.REPS_WEIGHT -> reps && weight && !duration && !distance
                MeasurementType.DURATION -> duration && !reps && !weight
                MeasurementType.DISTANCE_DURATION -> duration && distance && !reps && !weight
            }
            if (!valid) return failure("actual.measurement_type", "Actual values do not match exercise measurement type")

            return DomainResult.Success(
                PerformedSetValues(
                    reps = input.reps,
                    weightKg = input.weightKg,
                    durationSec = input.durationSec,
                    distanceM = input.distanceM
                )
            )
        }

        private fun failure(code: String, message: String): DomainResult<PerformedSetValues> =
            DomainResult.Failure(DomainError("workout.$code", message))
    }
}

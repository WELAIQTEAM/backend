package fitai.backend.core.domain.model.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.ValueObject
import java.math.BigDecimal

/** Target measurements belong to a planned set and are checked against its catalog exercise. */
class PlannedSetTargets private constructor(
    val reps: Int?,
    val weightKg: BigDecimal?,
    val durationSec: Int?,
    val distanceM: BigDecimal?,
) : ValueObject() {
    override fun equalityComponents(): List<Any?> = listOf(reps, weightKg, durationSec, distanceM)

    companion object {
        /** Storage cannot infer the historical catalog measurement type; recheck basic value invariants. */
        internal fun restore(
            reps: Int?, weightKg: BigDecimal?, durationSec: Int?, distanceM: BigDecimal?,
        ): DomainResult<PlannedSetTargets> {
            if (reps != null && reps < 0 ||
                weightKg?.signum() == -1 || durationSec != null && durationSec < 0 || distanceM?.signum() == -1
            ) return failure("target.negative", "Invalid stored target values")
            return DomainResult.Success(PlannedSetTargets(reps, weightKg, durationSec, distanceM))
        }

        fun create(draft: PlannedSetDraft, type: MeasurementType): DomainResult<PlannedSetTargets> {
            if (draft.reps != null && draft.reps < 0 ||
                draft.targetWeightKg?.signum() == -1 ||
                draft.targetDurationSec != null && draft.targetDurationSec < 0 ||
                draft.targetDistanceM?.signum() == -1
            ) {
                return failure(
                    "target.negative",
                    "Targets must be non-negative"
                )
            }

            val hasReps = draft.reps != null
            val weight = draft.targetWeightKg != null
            val duration = draft.targetDurationSec != null
            val distance = draft.targetDistanceM != null
            val valid = when (type) {
                MeasurementType.REPS -> hasReps && !duration && !distance
                MeasurementType.REPS_WEIGHT -> hasReps && weight && !duration && !distance
                MeasurementType.DURATION -> duration && !weight && draft.reps == null
                MeasurementType.DISTANCE_DURATION -> distance && duration && !weight && draft.reps == null
            }
            if (!valid) {
                return failure("target.measurement_type", "Targets do not match exercise measurement type")
            }

            return DomainResult.Success(
                PlannedSetTargets(
                    reps = draft.reps,
                    weightKg = draft.targetWeightKg,
                    durationSec = draft.targetDurationSec,
                    distanceM = draft.targetDistanceM,
                )
            )
        }

        private fun failure(code: String, message: String): DomainResult<PlannedSetTargets> =
            DomainResult.Failure(DomainError("workout.$code", message))
    }
}

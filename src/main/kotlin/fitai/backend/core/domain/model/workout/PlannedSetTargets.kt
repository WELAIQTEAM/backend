package fitai.backend.core.domain.model.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.ValueObject
import java.math.BigDecimal

/** Target measurements belong to a planned set and are checked against its catalog exercise. */
class PlannedSetTargets private constructor(
    val minReps: Int?,
    val maxReps: Int?,
    val weightKg: BigDecimal?,
    val durationSec: Int?,
    val distanceM: BigDecimal?,
) : ValueObject() {
    override fun equalityComponents(): List<Any?> = listOf(minReps, maxReps, weightKg, durationSec, distanceM)

    companion object {
        /** Storage cannot infer the historical catalog measurement type; recheck basic value invariants. */
        internal fun restore(
            minReps: Int?, maxReps: Int?, weightKg: BigDecimal?, durationSec: Int?, distanceM: BigDecimal?,
        ): DomainResult<PlannedSetTargets> {
            if (minReps != null && minReps < 0 || maxReps != null && maxReps < 0 ||
                minReps != null && maxReps != null && minReps > maxReps ||
                weightKg?.signum() == -1 || durationSec != null && durationSec < 0 || distanceM?.signum() == -1
            ) return failure("target.negative_or_inverted", "Invalid stored target values")
            return DomainResult.Success(PlannedSetTargets(minReps, maxReps, weightKg, durationSec, distanceM))
        }

        fun create(draft: PlannedSetDraft, type: MeasurementType): DomainResult<PlannedSetTargets> {
            if (draft.minReps != null && draft.minReps < 0 ||
                draft.maxReps != null && draft.maxReps < 0 ||
                draft.minReps != null && draft.maxReps != null && draft.minReps > draft.maxReps ||
                draft.targetWeightKg?.signum() == -1 ||
                draft.targetDurationSec != null && draft.targetDurationSec < 0 ||
                draft.targetDistanceM?.signum() == -1
            ) {
                return failure(
                    "target.negative_or_inverted",
                    "Targets must be non-negative and repetition range ordered"
                )
            }

            val reps = draft.minReps != null && draft.maxReps != null
            val weight = draft.targetWeightKg != null
            val duration = draft.targetDurationSec != null
            val distance = draft.targetDistanceM != null
            val valid = when (type) {
                MeasurementType.REPS -> reps && !weight && !duration && !distance
                MeasurementType.REPS_WEIGHT -> reps && !duration && !distance
                MeasurementType.DURATION -> duration && !weight && !distance && draft.minReps == null && draft.maxReps == null
                MeasurementType.DISTANCE_DURATION -> distance && duration && !weight && draft.minReps == null && draft.maxReps == null
            }
            if (!valid) {
                return failure("target.measurement_type", "Targets do not match exercise measurement type")
            }

            return DomainResult.Success(
                PlannedSetTargets(
                    minReps = draft.minReps,
                    maxReps = draft.maxReps,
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

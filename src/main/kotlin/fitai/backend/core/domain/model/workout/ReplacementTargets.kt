package fitai.backend.core.domain.model.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.flatMap
import java.math.BigDecimal

class ReplacementTargets(
    private val type: MeasurementType,
    private val history: List<PerformedSetValues>,
) {
    fun at(index: Int, original: PlannedSetDraft): DomainResult<PlannedSetTargets> =
        PlannedSetTargets.create(original, type).flatMap {
            val previous = history.getOrNull(index) ?: history.lastOrNull()
            val draft = if (previous != null) {
                PlannedSetDraft(original.kind, previous.reps, previous.weightKg, previous.durationSec, previous.distanceM)
            } else when (type) {
                MeasurementType.REPS -> PlannedSetDraft(reps = 0)
                MeasurementType.REPS_WEIGHT -> PlannedSetDraft(reps = 0, targetWeightKg = BigDecimal.ZERO)
                MeasurementType.DURATION -> PlannedSetDraft(targetDurationSec = 0)
                MeasurementType.DISTANCE_DURATION -> PlannedSetDraft(targetDurationSec = 0, targetDistanceM = BigDecimal.ZERO)
            }
            PlannedSetTargets.create(draft, type)
        }
}

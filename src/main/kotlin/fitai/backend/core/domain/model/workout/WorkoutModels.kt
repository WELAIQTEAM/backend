package fitai.backend.core.domain.model.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

enum class WorkoutStatus { SCHEDULED, IN_PROGRESS, FINISHED, SKIPPED }
enum class ExerciseOutcome { PENDING, PERFORMED, SKIPPED }
enum class SetOutcome { PERFORMED, SKIPPED }
enum class SetKind { WORKING, WARMUP }

data class PlannedSetDraft(
    val kind: SetKind = SetKind.WORKING,
    val minReps: Int? = null,
    val maxReps: Int? = null,
    val targetWeightKg: BigDecimal? = null,
    val targetDurationSec: Int? = null,
    val targetDistanceM: BigDecimal? = null,
)

/** The caller resolves measurementType from the catalog before replacing the plan. */
data class PlannedExerciseDraft(
    val exerciseId: UUID,
    val measurementType: MeasurementType,
    val notes: String? = null,
    val sets: List<PlannedSetDraft> = emptyList(),
    val restSeconds: Int = 0,
    val templateExerciseId: UUID? = null,
)

data class SetValues(
    val outcome: SetOutcome,
    val plannedSetId: UUID? = null,
    val kind: SetKind = SetKind.WORKING,
    val reps: Int? = null,
    val weightKg: BigDecimal? = null,
    val durationSec: Int? = null,
    val distanceM: BigDecimal? = null,
    val startedAt: Instant? = null,
    val finishedAt: Instant? = null,
)

data class PendingSet(val exerciseExecutionId: UUID, val plannedSetId: UUID)

data class CompletionPreview(
    val exercises: List<UUID>,
    val sets: List<PendingSet>,
    val emptyAdded: List<UUID>,
)

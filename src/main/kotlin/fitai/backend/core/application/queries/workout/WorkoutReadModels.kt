package fitai.backend.core.application.queries.workout

import fitai.backend.core.application.queries.catalog.ExerciseDetailView
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Read projections do not reconstruct the Workout aggregate. */
data class WorkoutSummary(
    val id: UUID,
    val title: String,
    val scheduledDate: LocalDate?,
    val startedAt: Instant?,
    val finishedAt: Instant?,
    val notes: String?,
    val programId: UUID,
    val skippedAt: Instant? = null,
    val templateId: UUID? = null,
) {
    val status: String
        get() = when {
            skippedAt != null -> "skipped"
            finishedAt != null -> "finished"
            startedAt != null -> "in_progress"
            else -> "scheduled"
        }
}

data class PlannedSetDetail(
    val id: UUID,
    val position: Int,
    val kind: String,
    val minReps: Int?,
    val maxReps: Int?,
    val targetWeightKg: BigDecimal?,
    val targetDurationSec: Int?,
    val targetDistanceM: BigDecimal?,
)

data class PlannedExerciseDetail(
    val id: UUID,
    val exerciseId: UUID,
    val position: Int,
    val notes: String?,
    val sets: List<PlannedSetDetail>,
    val supersetId: UUID? = null,
    val restSeconds: Int = 0,
)

data class SetExecutionDetail(
    val id: UUID,
    val plannedSetId: UUID?,
    val outcome: String,
    val position: Int?,
    val kind: String?,
    val reps: Int?,
    val weightKg: BigDecimal?,
    val durationSec: Int?,
    val distanceM: BigDecimal?,
    val startedAt: Instant?,
    val finishedAt: Instant?,
)

data class ExerciseExecutionDetail(
    val id: UUID,
    val plannedExerciseId: UUID?,
    val actualExerciseId: UUID?,
    val outcome: String,
    val position: Int?,
    val notes: String?,
    val sets: List<SetExecutionDetail>,
)

data class WorkoutDetail(
    val summary: WorkoutSummary,
    val plan: List<PlannedExerciseDetail>,
    val executions: List<ExerciseExecutionDetail>,
    val exercises: List<ExerciseDetailView> = emptyList(),
)

data class PendingSetDetail(val exerciseExecutionId: UUID, val plannedSetId: UUID)

data class CompletionPreviewDetail(
    val exercises: List<UUID>,
    val sets: List<PendingSetDetail>,
    val emptyAdded: List<UUID>,
)

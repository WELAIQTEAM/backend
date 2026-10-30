package fitai.backend.adapters.`in`.http.workout

import fitai.backend.core.application.queries.workout.CompletionPreviewDetail
import fitai.backend.core.application.queries.workout.WorkoutDetail
import fitai.backend.core.application.queries.workout.WorkoutSummary
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class WorkoutSummaryResponse(
    val id: UUID,
    val title: String,
    val scheduledDate: LocalDate?,
    val startedAtMs: Long?,
    val finishedAtMs: Long?,
    val notes: String?,
    val status: String,
)

data class PlannedSetResponse(
    val id: UUID,
    val position: Int,
    val setKind: String,
    val minReps: Int?,
    val maxReps: Int?,
    val targetWeightKg: BigDecimal?,
    val targetDurationSec: Int?,
    val targetDistanceM: BigDecimal?,
)

data class PlannedExerciseResponse(
    val id: UUID,
    val exerciseId: UUID,
    val position: Int,
    val notes: String?,
    val sets: List<PlannedSetResponse>,
)

data class SetExecutionResponse(
    val id: UUID,
    val plannedSetId: UUID?,
    val outcome: String,
    val position: Int?,
    val setKind: String?,
    val reps: Int?,
    val weightKg: BigDecimal?,
    val durationSec: Int?,
    val distanceM: BigDecimal?,
)

data class ExerciseExecutionResponse(
    val id: UUID,
    val plannedExerciseId: UUID?,
    val actualExerciseId: UUID?,
    val outcome: String,
    val position: Int?,
    val notes: String?,
    val sets: List<SetExecutionResponse>,
)

data class WorkoutResponse(
    val id: UUID,
    val title: String,
    val scheduledDate: LocalDate?,
    val startedAtMs: Long?,
    val finishedAtMs: Long?,
    val notes: String?,
    val status: String,
    val plan: List<PlannedExerciseResponse>,
    val executions: List<ExerciseExecutionResponse>,
)

data class PendingSetResponse(val exerciseExecutionId: UUID, val plannedSetId: UUID)
data class CompletionPreviewResponse(
    val exercises: List<UUID>,
    val sets: List<PendingSetResponse>,
    val emptyAdded: List<UUID>,
)

data class WorkoutErrorResponse(val detail: String, val code: String? = null, val workoutId: String? = null)

internal fun WorkoutSummary.toHttp(): WorkoutSummaryResponse = WorkoutSummaryResponse(
    id, title, scheduledDate, startedAt?.toEpochMilli(), finishedAt?.toEpochMilli(), notes, status,
)

internal fun WorkoutDetail.toHttp(): WorkoutResponse = WorkoutResponse(
    summary.id,
    summary.title,
    summary.scheduledDate,
    summary.startedAt?.toEpochMilli(),
    summary.finishedAt?.toEpochMilli(),
    summary.notes,
    summary.status,
    plan.map { exercise ->
        PlannedExerciseResponse(
            exercise.id, exercise.exerciseId, exercise.position, exercise.notes,
            exercise.sets.map { set ->
                PlannedSetResponse(
                    set.id, set.position, set.kind, set.minReps, set.maxReps,
                    set.targetWeightKg, set.targetDurationSec, set.targetDistanceM,
                )
            },
        )
    },
    executions.map { execution ->
        ExerciseExecutionResponse(
            execution.id, execution.plannedExerciseId, execution.actualExerciseId,
            execution.outcome, execution.position, execution.notes,
            execution.sets.map { set ->
                SetExecutionResponse(
                    set.id, set.plannedSetId, set.outcome, set.position, set.kind,
                    set.reps, set.weightKg, set.durationSec, set.distanceM,
                )
            },
        )
    },
)

internal fun CompletionPreviewDetail.toHttp(): CompletionPreviewResponse = CompletionPreviewResponse(
    exercises, sets.map { PendingSetResponse(it.exerciseExecutionId, it.plannedSetId) }, emptyAdded,
)

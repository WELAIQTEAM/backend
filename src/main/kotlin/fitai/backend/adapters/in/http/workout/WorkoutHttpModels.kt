package fitai.backend.adapters.`in`.http.workout

import fitai.backend.core.application.queries.workout.CompletionPreviewDetail
import fitai.backend.core.application.queries.workout.WorkoutDetail
import fitai.backend.core.application.queries.workout.WorkoutSummary
import fitai.backend.core.application.queries.catalog.ExerciseDetailView
import com.fasterxml.jackson.annotation.JsonInclude
import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.LocalDate
import java.util.*

@JsonInclude(JsonInclude.Include.NON_NULL)
data class WorkoutSummaryResponse(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    val id: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    val title: String,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true)
    val scheduledDate: LocalDate?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true)
    val startedAtMs: Long?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true)
    val finishedAtMs: Long?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true)
    val notes: String?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    val status: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Full catalog details for exercises referenced by the plan and executions")
    val exercises: List<ExerciseDetailView>,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class PlannedSetResponse(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val position: Int,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val setKind: String,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val minReps: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val maxReps: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val targetWeightKg: BigDecimal?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val targetDurationSec: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val targetDistanceM: BigDecimal?,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class PlannedExerciseResponse(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val exerciseId: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val position: Int,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val notes: String?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val sets: List<PlannedSetResponse>,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val supersetId: UUID? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") val restSeconds: Int = 0,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class SetExecutionResponse(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val plannedSetId: UUID?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val outcome: String,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val position: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val setKind: String?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val reps: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val weightKg: BigDecimal?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val durationSec: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val distanceM: BigDecimal?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val startedAtMs: Long?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val finishedAtMs: Long?,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ExerciseExecutionResponse(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val plannedExerciseId: UUID?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val actualExerciseId: UUID?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val outcome: String,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val position: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val notes: String?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val sets: List<SetExecutionResponse>,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class WorkoutResponse(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val title: String,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val scheduledDate: LocalDate?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val startedAtMs: Long?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val finishedAtMs: Long?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val notes: String?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val status: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val plan: List<PlannedExerciseResponse>,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val executions: List<ExerciseExecutionResponse>,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Full catalog details for the unique exercises referenced by the plan and executions") val exercises: List<ExerciseDetailView>,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class PendingSetResponse(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val exerciseExecutionId: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val plannedSetId: UUID
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class CompletionPreviewResponse(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val exercises: List<UUID>,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val sets: List<PendingSetResponse>,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val emptyAdded: List<UUID>,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class WorkoutErrorResponse(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val detail: String,
    @field:Schema(
        requiredMode = Schema.RequiredMode.NOT_REQUIRED,
        nullable = true
    ) val code: String? = null,
    @field:Schema(
        requiredMode = Schema.RequiredMode.NOT_REQUIRED,
        nullable = true
    ) val workoutId: String? = null
)

internal fun WorkoutDetail.toListHttp(): WorkoutSummaryResponse = WorkoutSummaryResponse(
    summary.id, summary.title, summary.scheduledDate, summary.startedAt?.toEpochMilli(),
    summary.finishedAt?.toEpochMilli(), summary.notes, summary.status, exercises,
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
            exercise.supersetId, exercise.restSeconds,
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
                    set.startedAt?.toEpochMilli(), set.finishedAt?.toEpochMilli(),
                )
            },
        )
    },
    exercises,
)

internal fun CompletionPreviewDetail.toHttp(): CompletionPreviewResponse = CompletionPreviewResponse(
    exercises, sets.map { PendingSetResponse(it.exerciseExecutionId, it.plannedSetId) }, emptyAdded,
)

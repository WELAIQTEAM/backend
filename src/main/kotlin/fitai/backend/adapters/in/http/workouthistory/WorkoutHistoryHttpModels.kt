package fitai.backend.adapters.`in`.http.workouthistory

import com.fasterxml.jackson.annotation.JsonInclude
import fitai.backend.core.application.queries.catalog.ExerciseMuscleView
import fitai.backend.core.application.queries.workout.WorkoutDetail
import java.math.BigDecimal
import java.util.*

@JsonInclude(JsonInclude.Include.NON_NULL)
data class WorkoutHistoryResponse(
    val programId: UUID,
    val templateId: UUID,
    val id: UUID,
    val title: String,
    val startedAtMs: Long,
    val finishedAtMs: Long,
    val exercises: List<HistoryExerciseResponse>,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class HistoryExerciseResponse(
    val id: UUID,
    val exerciseId: UUID?,
    val name: String?,
    val outcome: String,
    val position: Int?,
    val muscles: List<ExerciseMuscleView>,
    val sets: List<HistorySetResponse>,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class HistorySetResponse(
    val id: UUID,
    val position: Int?,
    val outcome: String,
    val kind: String?,
    val weightKg: BigDecimal?,
    val reps: Int?,
    val durationSec: Int?,
    val distanceM: BigDecimal?,
)

internal fun WorkoutDetail.toHistoryResponse(): WorkoutHistoryResponse {
    val catalog = exercises.associateBy { it.id }
    return WorkoutHistoryResponse(
        programId = summary.programId,
        templateId = summary.templateId,
        id = summary.id,
        title = summary.title,
        startedAtMs = summary.startedAt.toEpochMilli(),
        finishedAtMs = requireNotNull(summary.finishedAt).toEpochMilli(),
        exercises = executions.map { execution ->
            val exerciseId = execution.actualExerciseId
                ?: plan.firstOrNull { it.id == execution.plannedExerciseId }?.exerciseId
            HistoryExerciseResponse(
                id = execution.id,
                exerciseId = exerciseId,
                name = catalog[exerciseId]?.name,
                outcome = execution.outcome,
                position = execution.position,
                muscles = catalog[exerciseId]?.muscles.orEmpty(),
                sets = execution.sets.map { set ->
                    HistorySetResponse(
                        id = set.id,
                        position = set.position,
                        outcome = set.outcome,
                        kind = set.kind,
                        weightKg = set.weightKg,
                        reps = set.reps,
                        durationSec = set.durationSec,
                        distanceM = set.distanceM
                    )
                })
        }
    )
}

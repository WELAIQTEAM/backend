package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.SetExecutionRequest
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.RecordPlannedExerciseSetCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class RecordPlannedWorkoutSetMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "record_planned_workout_set",
        description = "Record a set by planned exercise ID; the execution is created automatically if needed."
    )
    fun recordPlannedWorkoutSet(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Planned exercise UUID") plannedExerciseId: String,
        @McpToolParam(
            description = "Optional replacement catalog exercise UUID",
            required = false
        ) actualExerciseId: String?,
        @McpToolParam(description = "Set outcome and actual values, with optional plannedSetId") set: SetExecutionRequest
    ): SetIdMcpResult =
        commands.recordPlannedExerciseSet(
            RecordPlannedExerciseSetCommand(
                workout.userId(),
                parseMcpUuid(workoutId, "workout_id"),
                parseMcpUuid(plannedExerciseId, "planned_exercise_id"),
                actualExerciseId?.let { parseMcpUuid(it, "actual_exercise_id") },
                set.toValues()
            )
        ).fold(
            onSuccess = { SetIdMcpResult(it) }, onFailure = { throw IllegalArgumentException(it.message) },
        )
}

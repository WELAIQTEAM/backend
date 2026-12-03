package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.ReplacePlannedExerciseCommand
import fitai.backend.core.application.commands.workout.ReplacePlannedExerciseHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ReplacePlannedWorkoutExerciseMcpTool(
    private val replacePlannedExerciseHandler: ReplacePlannedExerciseHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "replace_planned_workout_exercise",
        description = "Replace a planned exercise before completion if it has no recorded sets and its planned targets match the replacement."
    )
    fun replacePlannedWorkoutExercise(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Planned exercise UUID") plannedExerciseId: String,
        @McpToolParam(description = "Replacement catalog exercise UUID") exerciseId: String,
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val command = ReplacePlannedExerciseCommand(
            workout.userId(),
            id,
            parseMcpUuid(plannedExerciseId, "planned_exercise_id"),
            parseMcpUuid(exerciseId, "exercise_id")
        )
        return replacePlannedExerciseHandler.replacePlannedExercise(command).fold(
            onSuccess = { workout.response(id) }, onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

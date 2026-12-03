package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.SkipPlannedExerciseCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class SkipWorkoutExerciseMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(name = "skip_workout_exercise", description = "Explicitly skip one planned exercise in a running workout.")
    fun skipWorkoutExercise(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the planned exercise to skip") plannedExerciseId: String
    ): ExecutionIdMcpResult {
        val command = SkipPlannedExerciseCommand(
            workout.userId(),
            parseMcpUuid(workoutId, "workout_id"),
            parseMcpUuid(plannedExerciseId, "planned_exercise_id")
        )
        return commands.skipExercise(command).fold(
            onSuccess = { ExecutionIdMcpResult(it) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

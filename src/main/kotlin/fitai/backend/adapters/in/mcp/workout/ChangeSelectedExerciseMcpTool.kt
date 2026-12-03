package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.ChangeSelectedExerciseCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ChangeSelectedExerciseMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "change_selected_exercise",
        description = "Change a pending exercise selection before any set is recorded."
    )
    fun changeSelectedExercise(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the workout exercise execution") executionId: String,
        @McpToolParam(description = "UUID of the exercise from the exercise catalog") actualExerciseId: String
    ): OperationMcpResult {
        val command = ChangeSelectedExerciseCommand(
            workout.userId(),
            parseMcpUuid(workoutId, "workout_id"),
            parseMcpUuid(executionId, "execution_id"),
            parseMcpUuid(actualExerciseId, "actual_exercise_id"),
            null
        )

        return commands.changeSelectedExercise(command).fold(
            onSuccess = { OperationMcpResult("updated") },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

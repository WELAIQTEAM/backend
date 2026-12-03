package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.WorkoutByIdCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class DeleteUnstartedWorkoutMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "delete_unstarted_workout",
        description = "Delete a scheduled workout. An activated program must retain one workout."
    )
    fun deleteUnstartedWorkout(@McpToolParam(description = "UUID of the workout") workoutId: String): OperationMcpResult {
        val command = WorkoutByIdCommand(workout.userId(), parseMcpUuid(workoutId, "workout_id"))

        return commands.delete(command).fold(
            onSuccess = { OperationMcpResult("deleted") },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

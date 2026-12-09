package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.DeleteWorkoutCommand
import fitai.backend.core.application.commands.workout.DeleteWorkoutHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class DeleteUnstartedWorkoutMcpTool(
    private val deleteWorkoutHandler: DeleteWorkoutHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "delete_unstarted_workout",
        description = "Delete a scheduled workout."
    )
    fun deleteUnstartedWorkout(@McpToolParam(description = "UUID of the workout") workoutId: String): OperationMcpResult {
        val command = DeleteWorkoutCommand(workout.userId(), parseMcpUuid(workoutId, "workout_id"), scheduledOnly = true)

        return deleteWorkoutHandler.handle(command).fold(
            onSuccess = { OperationMcpResult("deleted") },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

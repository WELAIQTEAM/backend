package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.WorkoutByIdCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class StartWorkoutMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(name = "start_workout", description = "Start an existing scheduled workout and freeze its plan.")
    fun startWorkout(@McpToolParam(description = "UUID of the workout") workoutId: String): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workout.userId()
        val command = WorkoutByIdCommand(userId, id)

        return commands.start(command).fold(
            onSuccess = { workout.response(id) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

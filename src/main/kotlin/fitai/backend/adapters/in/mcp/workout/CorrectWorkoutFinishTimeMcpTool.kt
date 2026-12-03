package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.CorrectWorkoutFinishTimeCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class CorrectWorkoutFinishTimeMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(name = "correct_workout_finish_time", description = "Correct the finish time in Unix milliseconds UTC.")
    fun correctWorkoutFinishTime(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "Finish time as Unix epoch milliseconds UTC") finishedAtMs: Long
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workout.userId()
        val command = CorrectWorkoutFinishTimeCommand(userId, id, parseWorkoutInstant(finishedAtMs))

        return commands.correctFinishTime(command).fold(
            onSuccess = { workout.response(id) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

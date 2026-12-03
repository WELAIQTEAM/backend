package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class GetWorkoutMcpTool(
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(name = "get_workout", description = "Get a workout plan and recorded results.")
    fun getWorkout(@McpToolParam(description = "UUID of the workout") workoutId: String): WorkoutResponse =
        workout.response(parseMcpUuid(workoutId, "workout_id"))
}

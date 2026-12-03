package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.PlannedExerciseRequest
import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.ReplaceWorkoutPlanCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ReplaceWorkoutPlanMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "replace_workout_plan",
        description = "Replace the complete exercise and set plan before the workout starts."
    )
    fun replaceWorkoutPlan(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "Complete ordered replacement plan: each exercise has exerciseId (catalog UUID), optional notes, restSeconds (non-negative seconds, default 0), and sets; each set has setKind (working or warmup), minReps, maxReps, targetWeightKg, targetDurationSec, and targetDistanceM") exercises: List<PlannedExerciseRequest>
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workout.userId()
        val command = ReplaceWorkoutPlanCommand(userId, id, exercises.map { it.toCommand() })

        return commands.replacePlan(command).fold(
            onSuccess = { workout.response(id) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

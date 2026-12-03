package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.FinishWorkoutCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class FinishWorkoutMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "finish_workout",
        description = "Finish a workout with exact skipped IDs from the completion preview."
    )
    fun finishWorkout(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "Whether to confirm skipping the unresolved items from the completion preview") confirmSkips: Boolean,
        @McpToolParam(
            description = "Exact UUIDs of planned exercises to skip from the completion preview",
            required = false
        ) skipPlannedExerciseIds: List<String>?,
        @McpToolParam(
            description = "Exact UUIDs of planned sets to skip from the completion preview",
            required = false
        ) skipPlannedSetIds: List<String>?
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workout.userId()
        val command = FinishWorkoutCommand(
            userId,
            id,
            confirmSkips,
            skipPlannedExerciseIds.orEmpty().map { parseMcpUuid(it, "skip_planned_exercise_id") },
            skipPlannedSetIds.orEmpty().map { parseMcpUuid(it, "skip_planned_set_id") })

        return commands.finish(command).fold(
            onSuccess = { workout.response(id) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

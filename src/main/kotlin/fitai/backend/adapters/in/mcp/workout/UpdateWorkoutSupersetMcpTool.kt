package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.UpdateWorkoutSupersetCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class UpdateWorkoutSupersetMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "update_workout_superset",
        description = "Replace the planned exercises in a superset before starting the workout."
    )
    fun updateWorkoutSuperset(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Superset UUID") supersetId: String,
        @McpToolParam(description = "Adjacent planned exercise UUIDs with equal set counts") plannedExerciseIds: List<String>
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val command = UpdateWorkoutSupersetCommand(
            workout.userId(),
            id,
            parseMcpUuid(supersetId, "superset_id"),
            plannedExerciseIds.map { parseMcpUuid(it, "planned_exercise_id") })
        return commands.updateSuperset(command)
            .fold(onSuccess = { workout.response(id) }, onFailure = { throw IllegalArgumentException(it.message) })
    }
}

package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.RemoveWorkoutSupersetCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class RemoveWorkoutSupersetMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "remove_workout_superset",
        description = "Dissolve a planned superset while retaining its exercises."
    )
    fun removeWorkoutSuperset(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Superset UUID") supersetId: String
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        return commands.removeSuperset(
            RemoveWorkoutSupersetCommand(
                workout.userId(),
                id,
                parseMcpUuid(supersetId, "superset_id")
            )
        ).fold(onSuccess = { workout.response(id) }, onFailure = { throw IllegalArgumentException(it.message) })
    }
}

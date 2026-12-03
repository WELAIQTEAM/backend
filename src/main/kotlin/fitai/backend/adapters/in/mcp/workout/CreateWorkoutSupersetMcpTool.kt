package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.CreateWorkoutSupersetCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class CreateWorkoutSupersetMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "create_workout_superset",
        description = "Group at least two adjacent planned exercises with equal set counts before starting the workout."
    )
    fun createWorkoutSuperset(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Planned exercise UUIDs, not catalog exercise IDs") plannedExerciseIds: List<String>
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val command = CreateWorkoutSupersetCommand(
            workout.userId(),
            id,
            plannedExerciseIds.map { parseMcpUuid(it, "planned_exercise_id") })
        return commands.createSuperset(command)
            .fold(onSuccess = { workout.response(id) }, onFailure = { throw IllegalArgumentException(it.message) })
    }
}

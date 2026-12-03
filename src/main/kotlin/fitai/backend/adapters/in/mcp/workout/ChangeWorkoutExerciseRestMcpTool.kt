package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.ChangeExerciseRestCommand
import fitai.backend.core.application.commands.workout.ChangeExerciseRestHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ChangeWorkoutExerciseRestMcpTool(
    private val changeExerciseRestHandler: ChangeExerciseRestHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "change_workout_exercise_rest",
        description = "Change rest in seconds for a planned exercise before workout completion; zero disables rest."
    )
    fun changeWorkoutExerciseRest(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Planned exercise UUID") plannedExerciseId: String,
        @McpToolParam(description = "Non-negative rest interval in seconds") restSeconds: Int
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        return changeExerciseRestHandler.handle(
            ChangeExerciseRestCommand(
                workout.userId(),
                id,
                parseMcpUuid(plannedExerciseId, "planned_exercise_id"),
                restSeconds
            )
        ).fold(
            onSuccess = { workout.response(id) }, onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

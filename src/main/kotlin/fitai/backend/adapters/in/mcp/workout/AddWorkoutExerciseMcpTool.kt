package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutIdResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.AddWorkoutExerciseCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class AddWorkoutExerciseMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "add_workout_exercise",
        description = "Add an exercise to an in-progress workout and return its planned exercise ID."
    )
    fun addWorkoutExercise(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Catalog exercise UUID") exerciseId: String,
        @McpToolParam(
            description = "Optional exercise notes",
            required = false
        ) notes: String?
    ): WorkoutIdResponse =
        commands.addExercise(
            AddWorkoutExerciseCommand(
                workout.userId(),
                parseMcpUuid(workoutId, "workout_id"),
                parseMcpUuid(exerciseId, "exercise_id"),
                notes
            )
        ).fold(
            onSuccess = { WorkoutIdResponse(it) }, onFailure = { throw IllegalArgumentException(it.message) },
        )
}

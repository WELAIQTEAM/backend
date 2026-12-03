package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.SetExecutionRequest
import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.CorrectSkippedExerciseCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class CorrectSkippedWorkoutExerciseMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "correct_skipped_workout_exercise",
        description = "Correct a skipped exercise in a finished workout."
    )
    fun correctSkippedWorkoutExercise(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the workout exercise execution") executionId: String,
        @McpToolParam(description = "UUID of the exercise from the exercise catalog") actualExerciseId: String,
        @McpToolParam(description = "Recorded sets: each has outcome (performed or skipped), optional plannedSetId, setKind (working or warmup), reps, weightKg, durationSec, and distanceM") sets: List<SetExecutionRequest>
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workout.userId()
        val command = CorrectSkippedExerciseCommand(
            userId,
            id,
            parseMcpUuid(executionId, "execution_id"),
            parseMcpUuid(actualExerciseId, "actual_exercise_id"),
            sets.map { it.toValues() },
            null
        )

        return commands.correctSkippedExercise(command).fold(
            onSuccess = { workout.response(id) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

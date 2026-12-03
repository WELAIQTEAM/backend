package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.UpdateExecutionNotesCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class UpdateWorkoutExerciseNotesMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(name = "update_workout_exercise_notes", description = "Update notes on an actual exercise.")
    fun updateWorkoutExerciseNotes(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the workout exercise execution") executionId: String,
        @McpToolParam(
            description = "Exercise notes; omit or null to clear",
            required = false
        ) notes: String?
    ): OperationMcpResult {
        val command = UpdateExecutionNotesCommand(
            workout.userId(),
            parseMcpUuid(workoutId, "workout_id"),
            parseMcpUuid(executionId, "execution_id"),
            notes
        )

        return commands.updateExecutionNotes(command).fold(
            onSuccess = { OperationMcpResult("updated") },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

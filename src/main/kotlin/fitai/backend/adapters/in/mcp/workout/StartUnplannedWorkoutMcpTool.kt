package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.domain.model.workout.Workout.Companion.MAX_TITLE_LENGTH
import fitai.backend.core.application.commands.workout.CreateWorkoutCommand
import fitai.backend.core.application.commands.workout.CreateWorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class StartUnplannedWorkoutMcpTool(
    private val createWorkoutCommandHandler: CreateWorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(name = "start_unplanned_workout", description = "Start a workout now without a plan.")
    fun startUnplannedWorkout(
        @McpToolParam(description = "Program UUID") programId: String,
        @McpToolParam(description = "Workout title, 1 to $MAX_TITLE_LENGTH characters after trimming whitespace") title: String
    ): WorkoutResponse {
        val userId = workout.userId()
        val command = CreateWorkoutCommand(userId, parseMcpUuid(programId, "program_id"), title, null, true)

        return createWorkoutCommandHandler.create(command).fold(
            onSuccess = { workout.response(it) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

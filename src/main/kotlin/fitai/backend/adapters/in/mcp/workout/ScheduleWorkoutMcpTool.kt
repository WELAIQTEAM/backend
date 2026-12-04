package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.PlannedExerciseRequest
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
class ScheduleWorkoutMcpTool(
    private val createWorkoutCommandHandler: CreateWorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(name = "schedule_workout", description = "Schedule one workout for a calendar date in YYYY-MM-DD format.")
    fun scheduleWorkout(
        @McpToolParam(description = "Program UUID") programId: String,
        @McpToolParam(description = "Workout title, 1 to $MAX_TITLE_LENGTH characters after trimming whitespace") title: String,
        @McpToolParam(description = "Calendar date in YYYY-MM-DD format") scheduledDate: String,
        @McpToolParam(
            description = "Optional initial exercise plan, including restSeconds per exercise",
            required = false
        )
        exercises: List<PlannedExerciseRequest>?
    ): WorkoutResponse {
        val userId = workout.userId()
        val command = CreateWorkoutCommand(
            userId,
            parseMcpUuid(programId, "program_id"),
            title,
            parseWorkoutDate(scheduledDate),
            false,
            exercises.orEmpty().map { it.toCommand() },
        )

        return createWorkoutCommandHandler.create(command).fold(
            onSuccess = { workout.response(it) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

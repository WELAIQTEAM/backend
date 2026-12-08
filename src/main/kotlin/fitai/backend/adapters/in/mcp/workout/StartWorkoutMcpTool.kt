package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.mcp.program.failure
import fitai.backend.core.application.commands.workout.*
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class StartWorkoutMcpTool(private val handler: CreateWorkoutCommandHandler, private val workout: WorkoutMcpSupport) {
    @McpTool(name = "start_workout", description = "Start a workout using the resolved plan of the selected template.")
    fun startWorkout(
        @McpToolParam(description = "Template UUID") templateId: UUID): WorkoutResponse =
        handler.create(CreateWorkoutCommand(workout.userId(), templateId)).fold(workout::response, ::failure)
}

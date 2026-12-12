package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.mcp.program.toolResult
import fitai.backend.adapters.`in`.http.workout.toHttp
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.commands.workout.CreateWorkoutCommand
import fitai.backend.core.application.commands.workout.CreateWorkoutCommandHandler
import fitai.backend.core.application.queries.workout.GetWorkoutQuery
import fitai.backend.core.application.queries.workout.GetWorkoutQueryHandler
import fitai.backend.shared.domain.flatMap
import fitai.backend.shared.domain.map
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class StartWorkoutMcpTool(private val handler: CreateWorkoutCommandHandler, private val getWorkout: GetWorkoutQueryHandler) {
    @McpTool(name = "start_workout", description = "Start a workout using the resolved plan of the selected template.")
    fun startWorkout(
        @McpToolParam(description = "Template UUID") templateId: UUID): CallToolResult {
        val userId = currentMcpUserId()
        return handler.create(CreateWorkoutCommand(userId, templateId))
            .flatMap { getWorkout.handle(GetWorkoutQuery(userId, it)) }
            .map { it.toHttp() }
            .toolResult()
    }
}

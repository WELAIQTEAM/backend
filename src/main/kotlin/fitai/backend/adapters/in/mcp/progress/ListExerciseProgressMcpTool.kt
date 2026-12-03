package fitai.backend.adapters.`in`.mcp.progress

import fitai.backend.adapters.`in`.http.progress.ExerciseProgressPageResponse
import fitai.backend.adapters.`in`.http.progress.exercisePageHttp
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.queries.progress.ListExerciseProgressQuery
import fitai.backend.core.application.queries.progress.ListExerciseProgressQueryHandler
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ListExerciseProgressMcpTool(
    private val exercisesHandler: ListExerciseProgressQueryHandler,
) {
    @McpTool(name = "list_exercise_progress", description = "List performed exercises and their chart points for the authenticated user, with cursor pagination.")
    fun exercises(
        @McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String,
        @McpToolParam(description = "Page size from 1 to 100; defaults to 20", required = false) limit: Int?,
        @McpToolParam(description = "Opaque next cursor from the previous page; retain period and limit", required = false) cursor: String?,
    ): ExerciseProgressPageResponse {
        val query = ListExerciseProgressQuery(userId = currentMcpUserId(), period = period, limit = limit ?: 20, cursor = cursor)
        return exercisesHandler.handle(query).mcpResult().exercisePageHttp()
    }
}

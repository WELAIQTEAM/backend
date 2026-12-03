package fitai.backend.adapters.`in`.mcp.progress

import fitai.backend.adapters.`in`.http.progress.ExerciseSetPageResponse
import fitai.backend.adapters.`in`.http.progress.setPageHttp
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.queries.progress.ListExerciseSetsQuery
import fitai.backend.core.application.queries.progress.ListExerciseSetsQueryHandler
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ListExerciseProgressSetsMcpTool(
    private val setsHandler: ListExerciseSetsQueryHandler,
) {
    @McpTool(name = "list_exercise_progress_sets", description = "List performed sets for an exercise in the selected period, with cursor pagination.")
    fun sets(
        @McpToolParam(description = "Catalog exercise UUID") exerciseId: String,
        @McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String,
        @McpToolParam(description = "Page size from 1 to 100; defaults to 20", required = false) limit: Int?,
        @McpToolParam(description = "Opaque next cursor from the previous page; retain exercise, period and limit", required = false) cursor: String?,
    ): ExerciseSetPageResponse {
        val query = ListExerciseSetsQuery(userId = currentMcpUserId(), period = period, exerciseId = parseMcpUuid(exerciseId, "exercise_id"), limit = limit ?: 20, cursor = cursor)
        return setsHandler.handle(query).mcpResult().setPageHttp()
    }
}

package fitai.backend.adapters.`in`.mcp.progress

import fitai.backend.adapters.`in`.http.progress.ExerciseProgressResponse
import fitai.backend.adapters.`in`.http.progress.http
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.queries.progress.GetExerciseProgressQuery
import fitai.backend.core.application.queries.progress.GetExerciseProgressQueryHandler
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class GetExerciseProgressMcpTool(
    private val detailHandler: GetExerciseProgressQueryHandler,
) {
    @McpTool(name = "get_exercise_progress", description = "Get an exercise's chart and workout count for the period and personal best for all time.")
    fun detail(
        @McpToolParam(description = "Catalog exercise UUID") exerciseId: String,
        @McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String,
    ): ExerciseProgressResponse {
        val query = GetExerciseProgressQuery(userId = currentMcpUserId(), period = period, exerciseId = parseMcpUuid(exerciseId, "exercise_id"))
        return detailHandler.handle(query).mcpResult().http()
    }
}

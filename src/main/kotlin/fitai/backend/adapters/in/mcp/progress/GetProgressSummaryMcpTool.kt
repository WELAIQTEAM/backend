package fitai.backend.adapters.`in`.mcp.progress

import fitai.backend.adapters.`in`.http.progress.ProgressSummaryResponse
import fitai.backend.adapters.`in`.http.progress.http
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.queries.progress.GetProgressSummaryQuery
import fitai.backend.core.application.queries.progress.GetProgressSummaryQueryHandler
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class GetProgressSummaryMcpTool(
    private val summaryHandler: GetProgressSummaryQueryHandler,
) {
    @McpTool(name = "get_progress_summary", description = "Get total lifted volume, chart and best exercise progress for the authenticated user. Progress may update asynchronously.")
    fun summary(@McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String): ProgressSummaryResponse {
        val query = GetProgressSummaryQuery(userId = currentMcpUserId(), period = period)
        return summaryHandler.handle(query).mcpResult().http()
    }
}

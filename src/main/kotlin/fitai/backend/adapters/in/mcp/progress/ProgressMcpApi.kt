package fitai.backend.adapters.`in`.mcp.progress

import fitai.backend.adapters.`in`.http.progress.ExerciseProgressPageResponse
import fitai.backend.adapters.`in`.http.progress.ExerciseProgressResponse
import fitai.backend.adapters.`in`.http.progress.ExerciseSetPageResponse
import fitai.backend.adapters.`in`.http.progress.ProgressSummaryResponse
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam

interface ProgressMcpApi {
    @McpTool(name = "get_progress_summary", description = "Get total lifted volume, chart and best exercise progress for the authenticated user. Progress may update asynchronously.")
    fun summary(@McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String): ProgressSummaryResponse

    @McpTool(name = "list_exercise_progress", description = "List performed exercises and their chart points for the authenticated user, with cursor pagination.")
    fun exercises(
        @McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String,
        @McpToolParam(description = "Page size from 1 to 100; defaults to 20", required = false) limit: Int?,
        @McpToolParam(description = "Opaque next cursor from the previous page; retain period and limit", required = false) cursor: String?,
    ): ExerciseProgressPageResponse

    @McpTool(name = "get_exercise_progress", description = "Get an exercise's chart and workout count for the period and personal best for all time.")
    fun detail(
        @McpToolParam(description = "Catalog exercise UUID") exerciseId: String,
        @McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String,
    ): ExerciseProgressResponse

    @McpTool(name = "list_exercise_progress_sets", description = "List performed sets for an exercise in the selected period, with cursor pagination.")
    fun sets(
        @McpToolParam(description = "Catalog exercise UUID") exerciseId: String,
        @McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String,
        @McpToolParam(description = "Page size from 1 to 100; defaults to 20", required = false) limit: Int?,
        @McpToolParam(description = "Opaque next cursor from the previous page; retain exercise, period and limit", required = false) cursor: String?,
    ): ExerciseSetPageResponse
}

package fitai.backend.adapters.`in`.mcp.progress

import fitai.backend.adapters.`in`.http.progress.*
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.queries.progress.*
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ProgressMcpTools(
    private val summaryHandler: GetProgressSummaryQueryHandler,
    private val exercisesHandler: ListExerciseProgressQueryHandler,
    private val detailHandler: GetExerciseProgressQueryHandler,
    private val setsHandler: ListExerciseSetsQueryHandler,
) : ProgressMcpApi {
    @McpTool(name = "get_progress_summary", description = "Get total lifted volume, chart and best exercise progress for the authenticated user. Progress may update asynchronously.")
    override fun summary(@McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String): ProgressSummaryResponse {
        val query = GetProgressSummaryQuery(userId = currentMcpUserId(), period = period)
        return summaryHandler.handle(query).mcpResult().http()
    }

    @McpTool(name = "list_exercise_progress", description = "List performed exercises and their chart points for the authenticated user, with cursor pagination.")
    override fun exercises(
        @McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String,
        @McpToolParam(description = "Page size from 1 to 100; defaults to 20", required = false) limit: Int?,
        @McpToolParam(description = "Opaque next cursor from the previous page; retain period and limit", required = false) cursor: String?,
    ): ExerciseProgressPageResponse {
        val query = ListExerciseProgressQuery(userId = currentMcpUserId(), period = period, limit = limit ?: 20, cursor = cursor)
        return exercisesHandler.handle(query).mcpResult().exercisePageHttp()
    }

    @McpTool(name = "get_exercise_progress", description = "Get an exercise's chart and workout count for the period and personal best for all time.")
    override fun detail(
        @McpToolParam(description = "Catalog exercise UUID") exerciseId: String,
        @McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String,
    ): ExerciseProgressResponse {
        val query = GetExerciseProgressQuery(userId = currentMcpUserId(), period = period, exerciseId = parseMcpUuid(exerciseId, "exercise_id"))
        return detailHandler.handle(query).mcpResult().http()
    }

    @McpTool(name = "list_exercise_progress_sets", description = "List performed sets for an exercise in the selected period, with cursor pagination.")
    override fun sets(
        @McpToolParam(description = "Catalog exercise UUID") exerciseId: String,
        @McpToolParam(description = "Period: week, month, three_months, or all_time; UTC server time") period: String,
        @McpToolParam(description = "Page size from 1 to 100; defaults to 20", required = false) limit: Int?,
        @McpToolParam(description = "Opaque next cursor from the previous page; retain exercise, period and limit", required = false) cursor: String?,
    ): ExerciseSetPageResponse {
        val query = ListExerciseSetsQuery(userId = currentMcpUserId(), period = period, exerciseId = parseMcpUuid(exerciseId, "exercise_id"), limit = limit ?: 20, cursor = cursor)
        return setsHandler.handle(query).mcpResult().setPageHttp()
    }
}

private fun <T> DomainResult<T>.mcpResult(): T = fold(
    onSuccess = { it },
    onFailure = { throw IllegalArgumentException("${it.code}: ${it.message}") },
)

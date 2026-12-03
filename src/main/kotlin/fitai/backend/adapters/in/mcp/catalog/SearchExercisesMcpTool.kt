package fitai.backend.adapters.`in`.mcp.catalog

import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.queries.catalog.SearchExercisesQuery
import fitai.backend.core.application.queries.catalog.SearchExercisesQueryHandler
import fitai.backend.core.application.queries.catalog.ExerciseSummaryView
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class SearchExercisesMcpTool(
    private val searchExercisesHandler: SearchExercisesQueryHandler,
) {
    @McpTool(name = "search_exercises", description = "Find catalog exercises by name, category, or muscle.")
    fun searchExercises(
        @McpToolParam(required = false) query: String?,
        @McpToolParam(required = false) categoryId: Int?,
        @McpToolParam(required = false) muscleId: Int?,
        @McpToolParam(description = "Maximum 100 results") limit: Int,
    ): List<ExerciseSummaryView> {
        currentMcpUserId()
        val search = SearchExercisesQuery(
            query = query,
            categoryId = categoryId,
            muscleId = muscleId,
            measurementType = null,
            limit = limit.coerceIn(1, 100),
            offset = 0,
        )
        return searchExercisesHandler.handle(search)
    }
}

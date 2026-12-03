package fitai.backend.adapters.`in`.mcp.catalog

import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.queries.catalog.SearchMusclesQuery
import fitai.backend.core.application.queries.catalog.SearchMusclesQueryHandler
import fitai.backend.core.application.queries.catalog.MuscleView
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class SearchMusclesMcpTool(
    private val searchMusclesHandler: SearchMusclesQueryHandler,
) {
    @McpTool(name = "search_muscles", description = "Find catalog muscles by name and return their IDs for exercise muscle profiles.")
    fun searchMuscles(
        @McpToolParam(required = false) query: String?,
        @McpToolParam(description = "Maximum 100 results") limit: Int,
    ): List<MuscleView> {
        currentMcpUserId()
        val search = SearchMusclesQuery(query = query, limit = limit.coerceIn(1, 100))
        return searchMusclesHandler.handle(search)
    }
}

package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.adapters.`in`.http.program.toHttp
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.queries.program.ListProgramsQuery
import fitai.backend.core.application.queries.program.ListProgramsQueryHandler
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import fitai.backend.shared.domain.map
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ListProgramsMcpTool(
    private val listHandler: ListProgramsQueryHandler,
) {
    @McpTool(name = "list_programs", description = "List programs")
    fun list(
        @McpToolParam(description = "Optional status: draft, active or both comma-separated", required = false) status: String?,
        @McpToolParam(description = "Exact author provider", required = false) createdBy: String? = null,
    ): CallToolResult {
        val query = ListProgramsQuery.fromFilter(userId = currentMcpUserId(), status = status, createdBy = createdBy)
        return query.map(listHandler::handle).map { it.map { program -> program.toHttp() } }.toolResult()
    }
}

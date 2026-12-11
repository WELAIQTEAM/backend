package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.adapters.`in`.http.program.ProgramResponse
import fitai.backend.adapters.`in`.http.program.toHttp
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.queries.program.ListProgramsQuery
import fitai.backend.core.application.queries.program.ListProgramsQueryHandler
import fitai.backend.shared.domain.fold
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
        @McpToolParam(description = "Optional draft, scheduled, active or closed status", required = false) status: String?,
    ): List<ProgramResponse> {
        val query = ListProgramsQuery.fromFilter(userId = currentMcpUserId(), status = status)
        return query.map(listHandler::handle).fold(
            onSuccess = { it.map { program -> program.toHttp() } },
            onFailure = ::failure,
        )
    }
}

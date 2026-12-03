package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.adapters.`in`.http.program.ProgramResponse
import fitai.backend.adapters.`in`.http.program.toHttp
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.queries.program.GetProgramQuery
import fitai.backend.core.application.queries.program.GetProgramQueryHandler
import java.util.UUID
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class GetProgramMcpTool(
    private val getHandler: GetProgramQueryHandler,
) {
    @McpTool(name = "get_program", description = "Get program and progress")
    fun get(
        @McpToolParam(description = "Program UUID") programId: UUID,
    ): ProgramResponse {
        val query = GetProgramQuery(userId = currentMcpUserId(), programId = programId)
        return getHandler.handle(query).fold(
            onSuccess = { it.toHttp() },
            onFailure = ::failure,
        )
    }
}

package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.adapters.`in`.http.program.ProgramResponse
import fitai.backend.adapters.`in`.http.program.toHttp
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.commands.program.ActivateProgramCommand
import fitai.backend.core.application.commands.program.ActivateProgramHandler
import java.util.UUID
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ActivateProgramMcpTool(
    private val activateHandler: ActivateProgramHandler,
) {
    @McpTool(name = "activate_program", description = "Activate a prepared draft")
    fun activate(
        @McpToolParam(description = "Program UUID") programId: UUID,
    ): ProgramResponse {
        val query = ActivateProgramCommand(userId = currentMcpUserId(), programId = programId)
        return activateHandler.handle(query).fold(
            onSuccess = { it.toHttp() },
            onFailure = ::failure,
        )
    }
}

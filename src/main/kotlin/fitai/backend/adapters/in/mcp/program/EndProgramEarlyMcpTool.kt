package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.adapters.`in`.http.program.ProgramResponse
import fitai.backend.adapters.`in`.http.program.toHttp
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.commands.program.EndProgramEarlyCommand
import fitai.backend.core.application.commands.program.EndProgramEarlyHandler
import java.util.UUID
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class EndProgramEarlyMcpTool(
    private val endEarlyHandler: EndProgramEarlyHandler,
) {
    @McpTool(name = "end_program_early", description = "End a program and skip remaining scheduled workouts")
    fun endEarly(
        @McpToolParam(description = "Program UUID") programId: UUID,
    ): ProgramResponse {
        val query = EndProgramEarlyCommand(userId = currentMcpUserId(), programId = programId)
        return endEarlyHandler.handle(query).fold(
            onSuccess = { it.toHttp() },
            onFailure = ::failure,
        )
    }
}

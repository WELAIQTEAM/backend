package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.adapters.`in`.http.program.ReplaceProgramRequest
import fitai.backend.adapters.`in`.http.program.ReplacementResponse
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.commands.program.ReplaceProgramCommand
import fitai.backend.core.application.commands.program.ReplaceProgramHandler
import java.util.UUID
import fitai.backend.shared.domain.map
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ReplaceProgramMcpTool(
    private val replaceHandler: ReplaceProgramHandler,
) {
    @McpTool(name = "replace_program", description = "Switch from an active program to another active program or a prepared draft." + CHANGE_INSTRUCTION)
    fun replace(
        @McpToolParam(description = "Program UUID") programId: UUID,
        @McpToolParam(description = "Prepared replacement program") body: ReplaceProgramRequest,
        @McpToolParam(description = "Idempotency key reused for retries") key: String,
    ): CallToolResult {
        val query = ReplaceProgramCommand(
            userId = currentMcpUserId(),
            programId = programId,
            replacementProgramId = body.replacementProgramId,
            key = key,
        )
        return replaceHandler.handle(query).map { ReplacementResponse(it.oldProgramId, it.newProgramId) }.toolResult()
    }
}

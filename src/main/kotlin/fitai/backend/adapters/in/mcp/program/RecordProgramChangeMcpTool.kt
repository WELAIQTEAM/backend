package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.adapters.`in`.mcp.currentMcpProvider
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.commands.program.RecordProgramChangeCommand
import fitai.backend.core.application.commands.program.RecordProgramChangeHandler
import fitai.backend.core.application.queries.agent.AgentProviders
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component
import java.util.UUID

const val CHANGE_INSTRUCTION = " After editing an existing program call record_program_change once per user request " +
    "after all successful edits, even across multiple tools. Skip initial setup, failed edits and no-ops."

@Component
class RecordProgramChangeMcpTool(
    private val handler: RecordProgramChangeHandler,
    private val providers: AgentProviders,
) {
    @McpTool(name = "record_program_change", description = "Append a history entry." + CHANGE_INSTRUCTION)
    fun record(
        @McpToolParam(description = "Edited program UUID") programId: UUID,
        @McpToolParam(description = "Unique per request and program, reuse unchanged on retries, max 255 characters")
        idempotencyKey: String,
        @McpToolParam(description = "Only the user's edit request, never a transcript, max 8000 characters") prompt: String,
        @McpToolParam(description = "Brief outcome of successful edits only, max 1000 characters") summary: String,
    ): CallToolResult {
        val query = RecordProgramChangeCommand(
            userId = currentMcpUserId(), programId = programId, provider = currentMcpProvider(providers),
            key = idempotencyKey, prompt = prompt, summary = summary,
        )
        return handler.handle(query).toolResult()
    }
}

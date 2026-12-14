package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.adapters.`in`.http.program.CreateProgramRequest
import fitai.backend.adapters.`in`.http.program.toHttp
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.mcp.currentMcpProvider
import fitai.backend.core.application.queries.agent.AgentProviders
import fitai.backend.core.application.commands.program.CreateProgramCommand
import fitai.backend.core.application.commands.program.CreateProgramHandler
import fitai.backend.shared.domain.map
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class CreateProgramMcpTool(
    private val providers: AgentProviders,
    private val createHandler: CreateProgramHandler,
) {
    @McpTool(name = "create_program", description = "Create a draft and add workout templates. Finish with set_program_schedule for immediate training. To switch programs, call replace_program after setup.")
    fun create(
        @McpToolParam(description = "Program title, duration and ordered phases") body: CreateProgramRequest,
        @McpToolParam(description = "Only the user's initial program request, never the conversation, max 8000 characters", required = false)
        originalPrompt: String? = null,
    ): CallToolResult {
        val query = CreateProgramCommand(
            userId = currentMcpUserId(),
            title = body.title,
            durationWeeks = body.durationWeeks,
            phases = body.phasePlan(),
            createdBy = currentMcpProvider(providers),
            originalPrompt = originalPrompt,
        )
        return createHandler.handle(query).map { it.toHttp() }.toolResult()
    }
}

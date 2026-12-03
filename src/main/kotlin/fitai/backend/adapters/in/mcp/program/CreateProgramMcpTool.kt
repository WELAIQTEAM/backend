package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.adapters.`in`.http.program.CreateProgramRequest
import fitai.backend.adapters.`in`.http.program.ProgramResponse
import fitai.backend.adapters.`in`.http.program.toHttp
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.commands.program.CreateProgramCommand
import fitai.backend.core.application.commands.program.CreateProgramHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class CreateProgramMcpTool(
    private val createHandler: CreateProgramHandler,
) {
    @McpTool(name = "create_program", description = "Create a draft program")
    fun create(
        @McpToolParam(description = "Program calendar and ordered phases") body: CreateProgramRequest,
    ): ProgramResponse {
        val query = CreateProgramCommand(
            userId = currentMcpUserId(),
            title = body.title,
            startDate = body.startDate,
            durationWeeks = body.durationWeeks,
            phases = body.phasePlan(),
        )
        return createHandler.handle(query).fold(
            onSuccess = { it.toHttp() },
            onFailure = ::failure,
        )
    }
}

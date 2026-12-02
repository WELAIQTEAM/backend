package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.core.application.commands.program.*
import fitai.backend.core.application.queries.program.*
import fitai.backend.shared.domain.*
import java.util.UUID
import fitai.backend.adapters.`in`.http.program.*
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ProgramMcpTools(
    private val createHandler: CreateProgramHandler,
    private val listHandler: ListProgramsQueryHandler,
    private val getHandler: GetProgramQueryHandler,
    private val activateHandler: ActivateProgramHandler,
    private val endEarlyHandler: EndProgramEarlyHandler,
    private val replaceHandler: ReplaceProgramHandler,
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

    @McpTool(name = "list_programs", description = "List programs")
    fun list(
        @McpToolParam(description = "Optional draft, scheduled, active or closed status", required = false) status: String?,
    ): List<ProgramResponse> {
        val query = ListProgramsQuery(userId = currentMcpUserId(), status = status)
        return listHandler.handle(query).fold(
            onSuccess = { it.map { program -> program.toHttp() } },
            onFailure = ::failure,
        )
    }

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

    @McpTool(name = "replace_program", description = "Replace an open program with a prepared draft")
    fun replace(
        @McpToolParam(description = "Program UUID") programId: UUID,
        @McpToolParam(description = "Prepared replacement program") body: ReplaceProgramRequest,
        @McpToolParam(description = "Idempotency key reused for retries") key: String,
    ): ReplacementResponse {
        val query = ReplaceProgramCommand(
            userId = currentMcpUserId(),
            programId = programId,
            replacementProgramId = body.replacementProgramId,
            key = key,
        )
        return replaceHandler.handle(query).fold(
            onSuccess = { ReplacementResponse(it.oldProgramId, it.newProgramId) },
            onFailure = ::failure,
        )
    }

    private fun failure(error: DomainError): Nothing =
        throw IllegalArgumentException("${error.code}: ${error.message} ${error.metadata}".trim())
}

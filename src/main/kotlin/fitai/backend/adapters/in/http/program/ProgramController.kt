package fitai.backend.adapters.`in`.http.program

import fitai.backend.core.application.commands.program.*
import fitai.backend.core.application.queries.program.*
import fitai.backend.shared.domain.*
import java.util.UUID
import fitai.backend.adapters.`in`.http.ErrorResponse
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.RestController

@RestController
class ProgramController(
    private val createHandler: CreateProgramHandler,
    private val listHandler: ListProgramsQueryHandler,
    private val getHandler: GetProgramQueryHandler,
    private val activateHandler: ActivateProgramHandler,
    private val endEarlyHandler: EndProgramEarlyHandler,
    private val replaceHandler: ReplaceProgramHandler,
) : ProgramApi {
    override fun create(jwt: Jwt, body: CreateProgramRequest): ResponseEntity<*> {
        val query = CreateProgramCommand(
            userId = requireNotNull(jwt.subject),
            title = body.title,
            startDate = body.startDate,
            durationWeeks = body.durationWeeks,
            phases = body.phasePlan(),
        )
        return createHandler.handle(query).fold(
            onSuccess = { ResponseEntity.status(201).body(it.toHttp()) },
            onFailure = ::errorResponse,
        )
    }

    override fun list(jwt: Jwt, status: String?): ResponseEntity<*> {
        val query = ListProgramsQuery(userId = requireNotNull(jwt.subject), status = status)
        return listHandler.handle(query).fold(
            onSuccess = { ResponseEntity.status(200).body(it.map { program -> program.toHttp() }) },
            onFailure = ::errorResponse,
        )
    }

    override fun get(jwt: Jwt, programId: UUID): ResponseEntity<*> {
        val query = GetProgramQuery(userId = requireNotNull(jwt.subject), programId = programId)
        return getHandler.handle(query).fold(
            onSuccess = { ResponseEntity.status(200).body(it.toHttp()) },
            onFailure = ::errorResponse,
        )
    }

    override fun activate(jwt: Jwt, programId: UUID): ResponseEntity<*> {
        val query = ActivateProgramCommand(userId = requireNotNull(jwt.subject), programId = programId)
        return activateHandler.handle(query).fold(
            onSuccess = { ResponseEntity.status(200).body(it.toHttp()) },
            onFailure = ::errorResponse,
        )
    }

    override fun endEarly(jwt: Jwt, programId: UUID): ResponseEntity<*> {
        val query = EndProgramEarlyCommand(userId = requireNotNull(jwt.subject), programId = programId)
        return endEarlyHandler.handle(query).fold(
            onSuccess = { ResponseEntity.status(200).body(it.toHttp()) },
            onFailure = ::errorResponse,
        )
    }

    override fun replace(jwt: Jwt, programId: UUID, body: ReplaceProgramRequest, key: String): ResponseEntity<*> {
        val query = ReplaceProgramCommand(
            userId = requireNotNull(jwt.subject),
            programId = programId,
            replacementProgramId = body.replacementProgramId,
            key = key,
        )
        return replaceHandler.handle(query).fold(
            onSuccess = { ResponseEntity.status(200).body(ReplacementResponse(it.oldProgramId, it.newProgramId)) },
            onFailure = ::errorResponse,
        )
    }

    private fun errorResponse(error: DomainError): ResponseEntity<ErrorResponse> {
        val status = when {
            error.code == "program.not_found" -> 404
            error.code.endsWith(".invalid") -> 422
            else -> 409
        }
        return ResponseEntity.status(status).body(ErrorResponse(error))
    }
}

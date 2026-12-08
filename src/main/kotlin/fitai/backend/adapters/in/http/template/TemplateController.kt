package fitai.backend.adapters.`in`.http.template

import fitai.backend.core.domain.model.program.ProgramSchedule
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import java.time.LocalDate
import java.util.UUID
import fitai.backend.core.application.commands.template.*
import fitai.backend.core.application.queries.template.*
import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.adapters.`in`.http.workout.workoutStatus
import fitai.backend.shared.domain.*

@RestController
class TemplateController(
    private val createHandler: CreateWorkoutTemplateHandler,
    private val updateHandler: UpdateWorkoutTemplateHandler,
    private val getHandler: GetWorkoutTemplateQueryHandler,
    private val listHandler: ListWorkoutTemplatesQueryHandler,
    private val scheduleHandler: SetProgramScheduleHandler,
) : TemplateApi {
    override fun create(jwt: Jwt, programId: UUID, body: TemplateRequest): ResponseEntity<*> {
        val query = CreateWorkoutTemplateCommand(userId = requireNotNull(jwt.subject), programId = programId, title = body.title, exercises = body.exercises)
        return createHandler.handle(query).fold(onSuccess = { ResponseEntity.status(201).body(it.toHttp()) }, onFailure = ::errorResponse)
    }

    override fun update(jwt: Jwt, programId: UUID, templateId: UUID, body: TemplateRequest): ResponseEntity<*> {
        val query = UpdateWorkoutTemplateCommand(userId = requireNotNull(jwt.subject), programId = programId, templateId = templateId, title = body.title, exercises = body.exercises)
        return updateHandler.handle(query).fold(onSuccess = { ResponseEntity.ok(it.toHttp()) }, onFailure = ::errorResponse)
    }

    override fun get(jwt: Jwt, programId: UUID, templateId: UUID): ResponseEntity<*> {
        val query = GetWorkoutTemplateQuery(userId = requireNotNull(jwt.subject), programId = programId, templateId = templateId)
        return getHandler.handle(query).fold(onSuccess = { ResponseEntity.ok(it.toHttp()) }, onFailure = ::errorResponse)
    }

    override fun list(jwt: Jwt, programId: UUID, date: LocalDate?): ResponseEntity<*> {
        val query = ListWorkoutTemplatesQuery(userId = requireNotNull(jwt.subject), programId = programId, date = date)
        return listHandler.handle(query).fold(onSuccess = { ResponseEntity.ok(TemplatePreviewResponse(it.date, it.recommendedTemplateId, it.templates.map { t -> t.toHttp() })) }, onFailure = ::errorResponse)
    }

    override fun schedule(jwt: Jwt, programId: UUID, body: ProgramSchedule): ResponseEntity<*> {
        val query = SetProgramScheduleCommand(userId = requireNotNull(jwt.subject), programId = programId, schedule = body)
        return scheduleHandler.handle(query).fold(onSuccess = { ResponseEntity.ok(it) }, onFailure = ::errorResponse)
    }

    private fun errorResponse(error: DomainError) = ResponseEntity.status(workoutStatus(error)).body(ErrorResponse(error))
}

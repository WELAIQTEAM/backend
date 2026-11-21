package fitai.backend.adapters.`in`.http.progress

import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.core.application.queries.progress.*
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.fold
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
class ProgressController(
    private val summaryHandler: GetProgressSummaryQueryHandler,
    private val exercisesHandler: ListExerciseProgressQueryHandler,
    private val detailHandler: GetExerciseProgressQueryHandler,
    private val setsHandler: ListExerciseSetsQueryHandler,
) : ProgressApi {
    override fun summary(jwt: Jwt, period: String): ResponseEntity<*> {
        val query = GetProgressSummaryQuery(userId = requireNotNull(jwt.subject), period = period)
        return summaryHandler.handle(query).fold(onSuccess = { ResponseEntity.ok(it.http()) }, onFailure = ::failure)
    }
    override fun exercises(jwt: Jwt, period: String, limit: Int, cursor: String?): ResponseEntity<*> {
        val query = ListExerciseProgressQuery(userId = requireNotNull(jwt.subject), period = period, limit = limit, cursor = cursor)
        return exercisesHandler.handle(query).fold(onSuccess = { ResponseEntity.ok(it.exercisePageHttp()) }, onFailure = ::failure)
    }
    override fun detail(jwt: Jwt, exerciseId: UUID, period: String): ResponseEntity<*> {
        val query = GetExerciseProgressQuery(userId = requireNotNull(jwt.subject), period = period, exerciseId = exerciseId)
        return detailHandler.handle(query).fold(onSuccess = { ResponseEntity.ok(it.http()) }, onFailure = ::failure)
    }
    override fun sets(jwt: Jwt, exerciseId: UUID, period: String, limit: Int, cursor: String?): ResponseEntity<*> {
        val query = ListExerciseSetsQuery(userId = requireNotNull(jwt.subject), period = period, exerciseId = exerciseId, limit = limit, cursor = cursor)
        return setsHandler.handle(query).fold(onSuccess = { ResponseEntity.ok(it.setPageHttp()) }, onFailure = ::failure)
    }
    private fun failure(error: DomainError): ResponseEntity<ErrorResponse> = ResponseEntity
        .status(if (error.code == "progress.exercise.not_found") HttpStatus.NOT_FOUND else HttpStatus.UNPROCESSABLE_CONTENT)
        .body(ErrorResponse(error))
}

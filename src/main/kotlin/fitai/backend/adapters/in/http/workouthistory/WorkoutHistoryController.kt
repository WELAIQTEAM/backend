package fitai.backend.adapters.`in`.http.workouthistory

import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.adapters.`in`.http.workout.parseWorkoutInstant
import fitai.backend.core.application.queries.workout.ListWorkoutHistoryQuery
import fitai.backend.core.application.queries.workout.ListWorkoutHistoryQueryHandler
import fitai.backend.shared.domain.fold
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.RestController

@RestController
class WorkoutHistoryController(private val history: ListWorkoutHistoryQueryHandler) : WorkoutHistoryApi {
    override fun list(
        jwt: Jwt,
        startedFromMs: Long,
        startedToMs: Long,
        limit: Int,
        offset: Int,
    ): ResponseEntity<*> {
        if (startedFromMs !in 0..253_402_300_799_999L || startedToMs !in 0..253_402_300_799_999L) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                .body(ErrorResponse("workout.request.invalid", "Invalid workout request"))
        }

        val query = ListWorkoutHistoryQuery(
            userId = requireNotNull(jwt.subject),
            from = parseWorkoutInstant(startedFromMs),
            to = parseWorkoutInstant(startedToMs),
            limit = limit,
            offset = offset,
        )

        return history.handle(query)
            .fold(
                onSuccess = { ResponseEntity.ok(it.map { workout -> workout.toHistoryResponse() }) },
                onFailure = { ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(ErrorResponse(it)) },
            )
    }
}

package fitai.backend.adapters.`in`.http.workouthistory

import fitai.backend.adapters.`in`.http.workout.parseWorkoutInstant
import fitai.backend.core.application.queries.workout.WorkoutHistoryQuery
import fitai.backend.core.application.queries.workout.WorkoutHistoryQueryHandler
import fitai.backend.shared.domain.fold
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.RestController

@RestController
class WorkoutHistoryController(private val history: WorkoutHistoryQueryHandler) : WorkoutHistoryApi {
    override fun list(
        jwt: Jwt,
        startedFromMs: Long,
        startedToMs: Long,
        limit: Int,
        offset: Int,
    ): ResponseEntity<List<WorkoutHistoryResponse>> {
        val query = WorkoutHistoryQuery(
            userId = requireNotNull(jwt.subject),
            from = parseWorkoutInstant(startedFromMs),
            to = parseWorkoutInstant(startedToMs),
            limit = limit,
            offset = offset,
        )

        return history.handle(query)
            .fold(
                onSuccess = { ResponseEntity.ok(it.map { workout -> workout.toHistoryResponse() }) },
                onFailure = { throw IllegalArgumentException(it.message) },
            )
    }
}

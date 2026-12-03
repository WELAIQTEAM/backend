package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.http.workout.toHttp
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.core.application.queries.profile.GetProfileQuery
import fitai.backend.core.application.queries.profile.GetProfileQueryHandler
import fitai.backend.core.application.queries.workout.GetWorkoutQuery
import fitai.backend.core.application.queries.workout.GetWorkoutQueryHandler
import fitai.backend.shared.domain.fold
import java.time.Instant
import org.springframework.stereotype.Component

@Component
class WorkoutMcpSupport(
    private val getProfile: GetProfileQueryHandler,
    private val getWorkout: GetWorkoutQueryHandler,
) {
    fun userId(): String {
        val userId = currentMcpUserId()
        getProfile.handle(GetProfileQuery(userId)).fold(
            onSuccess = { },
            onFailure = { error("Create your profile before using workouts") },
        )
        return userId
    }

    fun response(id: java.util.UUID): WorkoutResponse {
        val query = GetWorkoutQuery(userId = userId(), workoutId = id)
        return getWorkout.handle(query).fold(
            onSuccess = { it.toHttp() },
            onFailure = { error(it.message) },
        )
    }
}

internal fun parseWorkoutDate(value: String): java.time.LocalDate = try {
    java.time.LocalDate.parse(value)
} catch (_: java.time.format.DateTimeParseException) {
    throw IllegalArgumentException("Date must be YYYY-MM-DD")
}

internal fun parseWorkoutInstant(value: Long): Instant {
    require(value in 0..253_402_300_799_999L) { "Time must be Unix milliseconds" }
    return Instant.ofEpochMilli(value)
}

package fitai.backend.adapters.`in`.http.workout

import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult

class WorkoutHttpException(val error: DomainError) : RuntimeException(error.message) {
    companion object {
        fun notFound() = WorkoutHttpException(DomainError("workout.not_found", "Workout not found"))
    }
}

internal fun <T> DomainResult<T>.valueOrThrowHttpException(): T = when (this) {
    is DomainResult.Success -> value
    is DomainResult.Failure -> throw WorkoutHttpException(error)
}

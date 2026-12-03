package fitai.backend.adapters.`in`.http.workout

import fitai.backend.shared.domain.DomainError

class WorkoutHttpException(val error: DomainError) : RuntimeException(error.message)

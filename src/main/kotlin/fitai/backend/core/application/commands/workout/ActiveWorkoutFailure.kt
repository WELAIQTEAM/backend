package fitai.backend.core.application.commands.workout

import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import java.util.UUID

internal fun activeWorkoutFailure(id: UUID): DomainResult.Failure = DomainResult.Failure(
    DomainError(
        "workout.already_in_progress",
        "Finish the current workout before starting another one",
        mapOf("workoutId" to id.toString()),
    )
)

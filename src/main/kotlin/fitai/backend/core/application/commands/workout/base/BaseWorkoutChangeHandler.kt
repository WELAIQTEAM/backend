package fitai.backend.core.application.commands.workout.base

import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.core.ports.profile.ProfileRepository
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.DomainResult.Companion.failure
import java.util.*

abstract class BaseWorkoutChangeHandler(
    private val profilesRepository: ProfileRepository,
    private val workoutsRepository: WorkoutRepository,
) {

    protected fun <T> change(userId: String, workoutId: UUID, operation: (Workout) -> DomainResult<T>): DomainResult<T> {
        if (profilesRepository.findById(userId) == null) return failure("workout.profile.required", "Create your profile before using workouts")
        val workout = workoutsRepository.findForUpdate(userId, workoutId)
            ?: return failure("workout.not_found", "Workout was not found")
        if (workout.skippedAt != null) return fitai.backend.core.domain.model.program.programConflict("Skipped workout is closed")
        val result = operation(workout)
        if (result is DomainResult.Success) {
            workoutsRepository.save(workout)
        }

        return result
    }
}

package fitai.backend.core.application.commands.workout

import fitai.backend.core.application.commands.workout.base.BaseWorkoutChangeHandler
import fitai.backend.core.ports.profile.ProfileRepository
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.*

data class RemovePlannedExerciseCommand(
    val userId: String,
    val workoutId: UUID,
    val plannedExerciseId: UUID
)

@Service
class RemovePlannedExerciseHandler(
    profilesRepository: ProfileRepository,
    workoutsRepository: WorkoutRepository,
) : BaseWorkoutChangeHandler(profilesRepository, workoutsRepository) {

    @Transactional
    fun removePlannedExercise(command: RemovePlannedExerciseCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) {
            it.removePlannedExercise(command.plannedExerciseId)
        }
}

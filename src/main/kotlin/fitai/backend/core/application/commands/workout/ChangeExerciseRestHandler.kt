package fitai.backend.core.application.commands.workout

import fitai.backend.core.application.commands.workout.base.BaseWorkoutChangeHandler
import fitai.backend.core.ports.profile.ProfileRepository
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class ChangeExerciseRestCommand(
    val userId: String,
    val workoutId: UUID,
    val plannedExerciseId: UUID,
    val restSeconds: Int,
)

@Service
class ChangeExerciseRestHandler(
    profilesRepository: ProfileRepository,
    workoutsRepository: WorkoutRepository,
) : BaseWorkoutChangeHandler(profilesRepository, workoutsRepository) {
    @Transactional
    fun handle(command: ChangeExerciseRestCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) {
            it.changeExerciseRest(command.plannedExerciseId, command.restSeconds)
        }
}

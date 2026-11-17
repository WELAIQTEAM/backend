package fitai.backend.core.application.commands.workout

import fitai.backend.core.application.commands.workout.base.BaseWorkoutChangeHandler
import fitai.backend.core.ports.profile.ProfileRepository
import fitai.backend.core.ports.workout.WorkoutExerciseCatalog
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class ReplacePlannedExerciseCommand(
    val userId: String,
    val workoutId: UUID,
    val plannedExerciseId: UUID,
    val exerciseId: UUID,
)

@Service
class ReplacePlannedExerciseHandler(
    profilesRepository: ProfileRepository,
    workoutsRepository: WorkoutRepository,
    private val exerciseCatalog: WorkoutExerciseCatalog,
) : BaseWorkoutChangeHandler(profilesRepository, workoutsRepository) {
    @Transactional
    fun replacePlannedExercise(command: ReplacePlannedExerciseCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { workout ->
            val measurementType = exerciseCatalog.measurementType(command.exerciseId)
            if (measurementType == null) {
                DomainResult.failure("exercise.not_found", "Exercise was not found")
            } else {
                workout.replacePlannedExercise(command.plannedExerciseId, command.exerciseId, measurementType)
            }
        }
}

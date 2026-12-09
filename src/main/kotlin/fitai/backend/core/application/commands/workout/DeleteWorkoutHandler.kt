package fitai.backend.core.application.commands.workout

import fitai.backend.core.domain.model.workout.WorkoutStatus
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.core.ports.progress.ProgressProjectionRepository
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class DeleteWorkoutCommand(val userId: String, val workoutId: UUID, val scheduledOnly: Boolean = false)

@Service
class DeleteWorkoutHandler(
    private val programRepository: ProgramRepository,
    private val workoutRepository: WorkoutRepository,
    private val progressProjectionRepository: ProgressProjectionRepository,
) {
    @Transactional
    fun handle(command: DeleteWorkoutCommand): DomainResult<Unit> {
        if (!programRepository.lockOwner(command.userId))
            return DomainResult.failure("workout.profile.required", "Create your profile before using workouts")
        val workout = workoutRepository.findForUpdate(command.userId, command.workoutId)
            ?: return DomainResult.failure("workout.not_found", "Workout was not found")
        if (command.scheduledOnly && workout.status != WorkoutStatus.SCHEDULED)
            return DomainResult.failure("workout.delete.forbidden", "This tool only deletes scheduled workouts")
        progressProjectionRepository.delete(command.userId, workout.id)
        workoutRepository.delete(workout)
        return DomainResult.success(Unit)
    }
}

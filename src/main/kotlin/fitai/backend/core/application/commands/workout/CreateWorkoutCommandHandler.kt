package fitai.backend.core.application.commands.workout

import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.core.ports.profile.ProfileRepository
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.fold
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate
import java.util.*

data class CreateWorkoutCommand(
    val userId: String,
    val title: String,
    val scheduledDate: LocalDate? = null,
    val startNow: Boolean = false,
)

@Service
class CreateWorkoutCommandHandler(
    private val profilesRepository: ProfileRepository,
    private val workoutRepository: WorkoutRepository,
    private val clock: Clock,
) {

    @Transactional
    fun create(command: CreateWorkoutCommand): DomainResult<UUID> {
        if (profilesRepository.findById(command.userId) == null) return DomainResult.failure(
            "profile.required",
            "Create your profile before using workouts"
        )
        if ((command.scheduledDate != null) == command.startNow) {
            return DomainResult.failure("date_or_start.invalid", "Choose scheduledDate or startNow")
        }
        if (command.startNow) {
            val current = workoutRepository.findInProgress(command.userId)
            if (current != null) return activeWorkoutFailure(current.id)
        }
        val result = if (command.startNow) {
            Workout.startUnplanned(command.userId, command.title, clock.instant())
        } else {
            Workout.schedule(command.userId, command.title, command.scheduledDate!!)
        }

        return result.fold(
            onSuccess = {
                workoutRepository.save(it)
                DomainResult.success(it.id)
            },
            onFailure = {
                DomainResult.failure(it)
            }
        )
    }

}

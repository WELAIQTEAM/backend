package fitai.backend.core.application.commands.workout

import fitai.backend.core.domain.model.workout.PlannedExerciseDraft
import fitai.backend.core.ports.workout.WorkoutExerciseCatalog
import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.core.domain.model.program.*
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
    val programId: UUID,
    val title: String,
    val scheduledDate: LocalDate? = null,
    val startNow: Boolean = false,
    val exercises: List<PlannedExerciseCommand> = emptyList(),
)

@Service
class CreateWorkoutCommandHandler(
    private val programRepository: ProgramRepository,
    private val workoutRepository: WorkoutRepository,
    private val clock: Clock,
    private val exerciseCatalog: WorkoutExerciseCatalog,
) {

    @Transactional
    fun create(command: CreateWorkoutCommand): DomainResult<UUID> {
        if (!programRepository.lockOwner(command.userId)) return DomainResult.failure(
            "profile.required",
            "Create your profile before using workouts"
        )
        if ((command.scheduledDate != null) == command.startNow) {
            return DomainResult.failure("date_or_start.invalid", "Choose scheduledDate or startNow")
        }
        val program = programRepository.find(command.userId, command.programId) ?: return missingProgram()
        if (program.closedAt != null) return programConflict("Program is closed")
        val now = clock.instant()
        val today = now.atZone(clock.zone).toLocalDate()
        val dateCheck = program.checkDate(command.scheduledDate ?: today)
        if (dateCheck is DomainResult.Failure) return dateCheck
        if (command.startNow) {
            val startCheck = program.checkStart(today)
            if (startCheck is DomainResult.Failure) return startCheck
            val current = workoutRepository.findInProgress(command.userId)
            if (current != null) return activeWorkoutFailure(current.id)
        }
        val drafts = command.exercises.map { item ->
            val type = exerciseCatalog.measurementType(item.exerciseId)
                ?: return DomainResult.failure("exercise.not_found", "Exercise was not found")
            PlannedExerciseDraft(item.exerciseId, type, item.notes, item.sets, item.restSeconds)
        }
        val result = if (command.startNow) {
            Workout.startUnplanned(command.programId, command.userId, command.title, now, exercises = drafts)
        } else {
            Workout.schedule(command.programId, command.userId, command.title, command.scheduledDate!!, exercises = drafts)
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

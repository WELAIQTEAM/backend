package fitai.backend.core.application.commands.workout

import fitai.backend.core.application.commands.workout.base.BaseWorkoutChangeHandler
import fitai.backend.core.domain.model.template.StartExerciseReplacement
import fitai.backend.core.domain.model.workout.ReplacementTargets
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.core.ports.template.TemplateRepository
import fitai.backend.core.ports.profile.ProfileRepository
import fitai.backend.core.ports.workout.WorkoutExerciseCatalog
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.map
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class ReplacePlannedExerciseCommand(
    val userId: String,
    val workoutId: UUID,
    val plannedExerciseId: UUID,
    val exerciseId: UUID,
    val useInFutureWorkouts: Boolean = false,
)

@Service
class ReplacePlannedExerciseHandler(
    profilesRepository: ProfileRepository,
    private val workoutsRepository: WorkoutRepository,
    private val programRepository: ProgramRepository,
    private val templateRepository: TemplateRepository,
    private val exerciseCatalog: WorkoutExerciseCatalog,
) : BaseWorkoutChangeHandler(profilesRepository, workoutsRepository) {
    @Transactional
    fun replacePlannedExercise(command: ReplacePlannedExerciseCommand): DomainResult<Unit> {
        if (command.useInFutureWorkouts && !programRepository.lockOwner(command.userId))
            return DomainResult.failure("workout.profile.required", "Create your profile before using workouts")
        return change(command.userId, command.workoutId) { workout ->
            val type = exerciseCatalog.measurementType(command.exerciseId)
                ?: return@change DomainResult.failure("exercise.not_found", "Exercise was not found")
            val history = workoutsRepository.lastPerformedSets(command.userId, command.exerciseId)
            val result = workout.replacePlannedExercise(command.plannedExerciseId, command.exerciseId, type, history)
            if (result is DomainResult.Failure || !command.useInFutureWorkouts) return@change result

            val rowId = workout.plannedExercises.single { it.id == command.plannedExerciseId }.templateExerciseId
            val template = templateRepository.find(command.userId, workout.templateId)
            if (rowId == null || template == null || template.programId != workout.programId ||
                template.exercises.none { it.templateExerciseId == rowId }
            ) return@change DomainResult.failure("template.not_found", "Workout template entry was not found")

            template.replaceRows(listOf(StartExerciseReplacement(rowId, command.exerciseId))) {
                ReplacementTargets(type, history)
            }.map { templateRepository.save(it) }
        }
    }
}

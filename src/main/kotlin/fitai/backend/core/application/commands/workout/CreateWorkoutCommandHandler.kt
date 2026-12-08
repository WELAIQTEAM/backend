package fitai.backend.core.application.commands.workout

import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.core.ports.template.TemplateRepository
import fitai.backend.core.ports.workout.WorkoutExerciseCatalog
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID

data class CreateWorkoutCommand(val userId: String, val templateId: UUID)

@Service
class CreateWorkoutCommandHandler(
    private val programRepository: ProgramRepository,
    private val templateRepository: TemplateRepository,
    private val workoutRepository: WorkoutRepository,
    private val exerciseCatalog: WorkoutExerciseCatalog,
    private val clock: Clock,
) {
    @Transactional
    fun create(command: CreateWorkoutCommand): DomainResult<UUID> {
        if (!programRepository.lockOwner(command.userId)) return DomainResult.failure("profile.required", "Create your profile first")
        val template = templateRepository.find(command.userId, command.templateId)
            ?: return DomainResult.failure("template.not_found", "Workout template was not found")
        val program = requireNotNull(programRepository.find(command.userId, template.programId))
        val now = clock.instant()
        val today = now.atZone(ZoneOffset.UTC).toLocalDate()
        return program.checkStart(today).flatMap { program.checkDate(today) }.flatMap {
            workoutRepository.findInProgress(command.userId)?.let { return activeWorkoutFailure(it.id) }
            templateRepository.resolve(template).plan(exerciseCatalog::measurementType).map { plan ->
                val workout = Workout.startFromTemplate(command.userId, program.id, template.id, template.title, plan, now)
                workoutRepository.save(workout)
                workout.id
            }
        }
    }
}

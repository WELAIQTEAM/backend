package fitai.backend.core.application.commands.template

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.domain.model.template.*
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.core.ports.template.TemplateRepository
import fitai.backend.core.ports.workout.WorkoutExerciseCatalog
import fitai.backend.shared.domain.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class UpdateWorkoutTemplateCommand(val userId: String, val programId: UUID, val templateId: UUID, val title: String, val exercises: List<TemplateExercise>)

@Service
class UpdateWorkoutTemplateHandler(private val programRepository: ProgramRepository, private val templateRepository: TemplateRepository,
    private val exerciseCatalog: WorkoutExerciseCatalog) {
    @Transactional
    fun handle(command: UpdateWorkoutTemplateCommand): DomainResult<WorkoutTemplate> {
        programRepository.lockOwner(command.userId)
        val program = programRepository.find(command.userId, command.programId) ?: return missingProgram()
        if (program.closedAt != null) return programConflict("Program is closed")
        if (templateRepository.find(command.userId, command.templateId)?.programId != program.id)
            return DomainResult.failure("template.not_found", "Workout template was not found")
        val template = WorkoutTemplate(command.templateId, program.id, command.title.trim(), command.exercises)
        return template.plan(exerciseCatalog::measurementType).map {
            templateRepository.save(template)
            template
        }
    }
}

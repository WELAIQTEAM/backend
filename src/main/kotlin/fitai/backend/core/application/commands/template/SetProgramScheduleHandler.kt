package fitai.backend.core.application.commands.template

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.core.ports.template.TemplateRepository
import fitai.backend.shared.domain.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

data class SetProgramScheduleCommand(
    val userId: String,
    val programId: UUID,
    val weekdays: List<Int>,
    val templateIds: List<UUID>,
    val activateWhenReady: Boolean = false,
)

@Service
class SetProgramScheduleHandler(
    private val programRepository: ProgramRepository,
    private val templateRepository: TemplateRepository,
    private val clock: Clock,
) {
    @Transactional
    fun handle(command: SetProgramScheduleCommand): DomainResult<ProgramSchedule> {
        programRepository.lockOwner(command.userId)
        val program = programRepository.find(command.userId, command.programId) ?: return missingProgram()
        val available = templateRepository.list(program.id).map { it.id }.toSet()
        return program.configureSchedule(command.weekdays, command.templateIds, available).flatMap { configured ->
            if (command.activateWhenReady) {
                configured.finishSetup(clock.instant())
            } else {
                DomainResult.success(configured)
            }
        }.map { ready ->
            programRepository.setSchedule(program.id, ready.schedule)
            if (ready.activatedAt != program.activatedAt) programRepository.saveLifecycle(ready)
            ready.schedule
        }
    }
}

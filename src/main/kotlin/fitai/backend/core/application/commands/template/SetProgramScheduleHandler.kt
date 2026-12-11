package fitai.backend.core.application.commands.template

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.domain.model.program.ProgramSchedule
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
    val schedule: ProgramSchedule,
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
        val (days, cycle) = command.schedule
        val available = templateRepository.list(program.id).map { it.id }.toSet()
        if (days.isEmpty() || days.any { it !in 1..7 } || days.distinct().size != days.size ||
            cycle.isEmpty() || cycle.any { it !in available })
            return DomainResult.failure("program.schedule.invalid", "Provide distinct weekdays and a cycle of templates from this program")
        val schedule = ProgramSchedule(days.sorted(), cycle)
        val configured = program.copy(schedule = schedule)
        val result = if (command.activateWhenReady) configured.activate(clock.instant()) else DomainResult.success(configured)
        return result.map { ready ->
            programRepository.setSchedule(program.id, schedule)
            if (ready.activatedAt != program.activatedAt) programRepository.saveLifecycle(ready)
            schedule
        }
    }
}

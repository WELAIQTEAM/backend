package fitai.backend.core.application.commands.program

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.shared.domain.*
import fitai.backend.core.application.queries.program.ProgramView
import fitai.backend.core.application.queries.program.view
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

data class EndProgramEarlyCommand(val userId: String, val programId: UUID)

@Service
class EndProgramEarlyHandler(
    private val programRepository: ProgramRepository,
    private val clock: Clock,
    private val programClosure: ProgramClosure,
) {
    @Transactional
    fun handle(query: EndProgramEarlyCommand): DomainResult<ProgramView> {
        programRepository.lockOwner(query.userId)
        val program = programRepository.find(query.userId, query.programId) ?: return missingProgram()
        val at = clock.instant()
        return program.close(at, "ended_early", programRepository.running(program.id)).map {
            if (program.closedAt == null) programClosure.saveAndSkip(it, at)
            programRepository.view(it, LocalDate.now(clock))
        }
    }
}

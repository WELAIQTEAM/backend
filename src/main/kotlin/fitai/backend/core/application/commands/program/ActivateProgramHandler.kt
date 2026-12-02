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

data class ActivateProgramCommand(val userId: String, val programId: UUID)

@Service
class ActivateProgramHandler(
    private val programRepository: ProgramRepository,
    private val clock: Clock,
) {
    @Transactional
    fun handle(query: ActivateProgramCommand): DomainResult<ProgramView> {
        programRepository.lockOwner(query.userId)
        val program = programRepository.find(query.userId, query.programId) ?: return missingProgram()
        return program.activate(clock.instant(), programRepository.counts(program.id)).map {
            programRepository.saveLifecycle(it)
            programRepository.view(it, LocalDate.now(clock))
        }
    }
}

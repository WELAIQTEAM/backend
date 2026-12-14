package fitai.backend.core.application.queries.program

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.shared.domain.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

data class GetProgramQuery(val userId: String, val programId: UUID)

@Service
class GetProgramQueryHandler(
    private val programRepository: ProgramRepository,
    private val clock: Clock,
) {
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    fun handle(query: GetProgramQuery): DomainResult<ProgramView> {
        val program = programRepository.find(query.userId, query.programId) ?: return missingProgram()
        return DomainResult.success(programRepository.view(program, LocalDate.now(clock)).copy(
            originalPrompt = programRepository.originalPrompt(query.userId, query.programId),
            changes = programRepository.history(query.userId, query.programId),
        ))
    }
}

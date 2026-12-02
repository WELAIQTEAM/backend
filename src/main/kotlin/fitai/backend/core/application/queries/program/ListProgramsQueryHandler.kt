package fitai.backend.core.application.queries.program

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.shared.domain.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate

data class ListProgramsQuery(val userId: String, val status: String?)

@Service
class ListProgramsQueryHandler(
    private val programRepository: ProgramRepository,
    private val clock: Clock,
) {
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    fun handle(query: ListProgramsQuery): DomainResult<List<ProgramView>> {
        val status = query.status
        if (status != null && status !in setOf("draft", "scheduled", "active", "closed")) {
            return DomainResult.failure("program.status.invalid", "Invalid program status")
        }
        val today = LocalDate.now(clock)
        return DomainResult.success(programRepository.list(query.userId)
            .filter { status == null || it.status(today) == status }.map { programRepository.view(it, today) })
    }
}

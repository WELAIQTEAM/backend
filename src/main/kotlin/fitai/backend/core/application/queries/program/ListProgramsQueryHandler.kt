package fitai.backend.core.application.queries.program

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.shared.domain.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate

data class ListProgramsQuery(val userId: String, val status: ProgramStatus?) {
    companion object {
        fun fromFilter(userId: String, status: String?): DomainResult<ListProgramsQuery> {
            val filter = status?.let { value ->
                ProgramStatus.entries.firstOrNull { it.wireValue == value }
                    ?: return DomainResult.failure("program.status.invalid", "Invalid program status")
            }
            return DomainResult.success(ListProgramsQuery(userId, filter))
        }
    }
}

@Service
class ListProgramsQueryHandler(
    private val programRepository: ProgramRepository,
    private val clock: Clock,
) {
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    fun handle(query: ListProgramsQuery): List<ProgramView> {
        val today = LocalDate.now(clock)
        return programRepository.list(query.userId)
            .filter { query.status == null || it.status() == query.status }
            .map { programRepository.view(it, today) }
    }
}

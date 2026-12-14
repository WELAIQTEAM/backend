package fitai.backend.core.application.queries.program

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramReadRepository
import fitai.backend.shared.domain.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate

data class ListProgramsQuery(val userId: String, val statuses: Set<ProgramStatus>, val createdBy: String?) {
    companion object {
        fun fromFilter(userId: String, status: String?, createdBy: String? = null): DomainResult<ListProgramsQuery> {
            val filter = status?.split(",").orEmpty().map { value ->
                ProgramStatus.entries.firstOrNull { it.wireValue == value }
                    ?: return DomainResult.failure("program.status.invalid", "Invalid program status")
            }
            return DomainResult.success(ListProgramsQuery(userId, filter.toSet(), createdBy))
        }
    }
}

@Service
class ListProgramsQueryHandler(
    private val programRepository: ProgramReadRepository,
    private val clock: Clock,
) {
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    fun handle(query: ListProgramsQuery): List<ProgramView> {
        val today = LocalDate.now(clock)
        return programRepository.list(query.userId, query.statuses, query.createdBy).map {
            it.program.view(today, it.counts).copy(originalPromptPreview = it.preview)
        }
    }
}

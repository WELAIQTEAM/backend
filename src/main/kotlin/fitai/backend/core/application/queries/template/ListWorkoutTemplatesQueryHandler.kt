package fitai.backend.core.application.queries.template

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.domain.model.template.WorkoutTemplate
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.core.ports.template.TemplateRepository
import fitai.backend.shared.domain.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.*
import java.util.UUID

data class ListWorkoutTemplatesQuery(val userId: String, val programId: UUID, val date: LocalDate?)
data class TemplatePreview(val date: LocalDate, val recommendedTemplateId: UUID?, val templates: List<WorkoutTemplate>)

@Service
class ListWorkoutTemplatesQueryHandler(private val programRepository: ProgramRepository, private val templateRepository: TemplateRepository,
    private val clock: Clock) {
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun handle(query: ListWorkoutTemplatesQuery): DomainResult<TemplatePreview> {
        val program = programRepository.find(query.userId, query.programId) ?: return missingProgram()
        val date = query.date ?: LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC)
        return DomainResult.success(TemplatePreview(date, program.schedule.recommended(program.startDate, program.durationWeeks, date),
            templateRepository.list(program.id).map(templateRepository::resolve)))
    }
}

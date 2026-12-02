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

data class CreateProgramCommand(val userId: String, val title: String, val startDate: LocalDate, val durationWeeks: Int, val phases: List<ProgramPhase>)

@Service
class CreateProgramHandler(
    private val programRepository: ProgramRepository,
    private val clock: Clock,
) {
    @Transactional
    fun handle(query: CreateProgramCommand): DomainResult<ProgramView> {
        if (!programRepository.lockOwner(query.userId)) return DomainResult.failure("profile.required", "Create your profile first")
        return TrainingProgram.draft(query.userId, query.title, query.startDate, query.durationWeeks, query.phases).map {
            programRepository.create(it)
            programRepository.view(it, LocalDate.now(clock))
        }
    }
}

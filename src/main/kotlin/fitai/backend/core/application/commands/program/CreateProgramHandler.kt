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

data class CreateProgramCommand(val userId: String, val title: String, val durationWeeks: Int, val phases: List<ProgramPhase>,
    val createdBy: String? = null, val originalPrompt: String? = null)

@Service
class CreateProgramHandler(
    private val programRepository: ProgramRepository,
    private val clock: Clock,
) {
    @Transactional
    fun handle(query: CreateProgramCommand): DomainResult<ProgramView> {
        if (!programRepository.lockOwner(query.userId)) return DomainResult.failure("profile.required", "Create your profile first")
        if ((query.originalPrompt?.length ?: 0) > 8000)
            return DomainResult.failure("program.prompt.invalid", "Use at most 8000 characters")
        return TrainingProgram.draft(query.userId, query.title, query.durationWeeks, query.phases).map {
            val created = programRepository.create(it, query.createdBy, query.originalPrompt?.takeUnless(String::isBlank))
            programRepository.view(created, LocalDate.now(clock))
        }
    }
}

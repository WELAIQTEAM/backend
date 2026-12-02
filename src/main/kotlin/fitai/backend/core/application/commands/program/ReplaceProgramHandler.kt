package fitai.backend.core.application.commands.program

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.shared.domain.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

data class ReplaceProgramCommand(val userId: String, val programId: UUID, val replacementProgramId: UUID, val key: String)

@Service
class ReplaceProgramHandler(
    private val programRepository: ProgramRepository,
    private val clock: Clock,
    private val programClosure: ProgramClosure,
) {
    @Transactional
    fun handle(query: ReplaceProgramCommand): DomainResult<ProgramReplacement> {
        if (query.key.isBlank() || query.key.length > 255) return DomainResult.failure("program.key.invalid", "Provide a key of 1 to 255 characters")
        programRepository.lockOwner(query.userId)
        val replacement = ProgramReplacement(query.programId, query.replacementProgramId)
        programRepository.replacement(query.userId, query.key)?.let {
            return if (it == replacement) DomainResult.success(it)
            else DomainResult.failure("program.key.conflict", "Key already used for a different replacement")
        }
        val old = programRepository.find(query.userId, query.programId) ?: return missingProgram()
        val draft = programRepository.find(query.userId, query.replacementProgramId) ?: return missingProgram()
        if (old.id == draft.id || draft.activatedAt != null) return programConflict("Replacement must be another draft")
        val at = clock.instant()
        return old.close(at, "replaced", programRepository.running(old.id)).flatMap { closed ->
            draft.activate(at, programRepository.counts(draft.id)).map { activated ->
                programClosure.saveAndSkip(closed, at)
                programRepository.saveLifecycle(activated)
                programRepository.recordReplacement(query.userId, query.key, replacement, at)
                replacement
            }
        }
    }
}

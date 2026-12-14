package fitai.backend.core.application.commands.program

import fitai.backend.core.domain.model.program.ProgramChange
import fitai.backend.core.domain.model.program.missingProgram
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class RecordProgramChangeCommand(
    val userId: String,
    val programId: UUID,
    val provider: String?,
    val key: String,
    val prompt: String,
    val summary: String,
)

@Service
class RecordProgramChangeHandler(private val programRepository: ProgramRepository) {
    @Transactional
    fun handle(command: RecordProgramChangeCommand): DomainResult<ProgramChange> {
        val (userId, programId, provider, key, prompt, summary) = command
        if (provider == null || prompt.isBlank() || prompt.length > 8000 || summary.isBlank() || summary.length > 1000)
            return DomainResult.failure("program.change.invalid", "Provide an authenticated client, request and short summary")
        if (key.isBlank() || key.length > 255)
            return DomainResult.failure("program.key.invalid", "Provide a key of up to 255 characters")

        if (!programRepository.lockOwner(userId) || programRepository.find(userId, programId) == null)
            return missingProgram()
        val previous = programRepository.change(userId, programId, key)
        if (previous != null) {
            if (previous.provider != provider || previous.prompt != prompt || previous.summary != summary)
                return DomainResult.failure("program.key.conflict", "Key already used for another change")
            return DomainResult.success(previous)
        }
        return DomainResult.success(programRepository.recordChange(userId, programId, key, provider, prompt, summary))
    }
}

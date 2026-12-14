package fitai.backend.core.ports.program

import fitai.backend.core.domain.model.program.*
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

interface ProgramRepository {
    /** Serialize lifecycle commands across the user's programs, including activation and workout starts. */
    fun lockOwner(userId: String): Boolean
    fun find(userId: String, id: UUID): TrainingProgram?
    fun create(program: TrainingProgram, createdBy: String?, originalPrompt: String?): TrainingProgram
    fun history(userId: String, programId: UUID): List<ProgramChange>
    fun originalPrompt(userId: String, programId: UUID): String?
    fun change(userId: String, programId: UUID, key: String): ProgramChange?
    fun recordChange(userId: String, programId: UUID, key: String, provider: String, prompt: String, summary: String): ProgramChange
    fun setStartDateIfAbsent(programId: UUID, date: LocalDate)
    fun setSchedule(programId: UUID, schedule: ProgramSchedule)
    fun saveLifecycle(program: TrainingProgram)
    fun counts(id: UUID): WorkoutCounts

    fun running(id: UUID): UUID?
    fun replacement(userId: String, key: String): ProgramReplacement?
    fun recordReplacement(userId: String, key: String, replacement: ProgramReplacement, at: Instant)
}

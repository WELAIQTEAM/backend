package fitai.backend.core.ports.program

import fitai.backend.core.domain.model.program.*
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

interface ProgramRepository {
    /** Serialize lifecycle commands across the user's programs, including activation and workout starts. */
    fun lockOwner(userId: String): Boolean
    fun find(userId: String, id: UUID): TrainingProgram?
    fun list(userId: String): List<TrainingProgram>
    fun create(program: TrainingProgram)
    fun setStartDateIfAbsent(programId: UUID, date: LocalDate)
    fun setSchedule(programId: UUID, schedule: ProgramSchedule)
    fun saveLifecycle(program: TrainingProgram)
    fun counts(id: UUID): WorkoutCounts

    fun running(id: UUID): UUID?
    fun replacement(userId: String, key: String): ProgramReplacement?
    fun recordReplacement(userId: String, key: String, replacement: ProgramReplacement, at: Instant)
}

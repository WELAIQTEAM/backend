package fitai.backend.core.domain.model.program

import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

data class ProgramPhase(val title: String, val durationWeeks: Int)
data class WorkoutCounts(val total: Int, val finished: Int, val skipped: Int)
data class ProgramReplacement(val oldProgramId: UUID, val newProgramId: UUID)

data class TrainingProgram(
    val id: UUID,
    val userId: String,
    val title: String,
    val startDate: LocalDate,
    val durationWeeks: Int,
    val phases: List<ProgramPhase>,
    val activatedAt: Instant? = null,
    val closedAt: Instant? = null,
    val closureReason: String? = null,
) {
    fun status(today: LocalDate): String = when {
        closedAt != null -> "closed"
        activatedAt == null -> "draft"
        today < startDate -> "scheduled"
        else -> "active"
    }

    fun checkDate(date: LocalDate): DomainResult<Unit> =
        if (ChronoUnit.DAYS.between(startDate, date) in 0 until durationWeeks * 7L) DomainResult.success(Unit)
        else DomainResult.failure("program.date.invalid", "Workout date falls outside the program")

    fun checkStart(today: LocalDate): DomainResult<Unit> =
        if (status(today) == "active") DomainResult.success(Unit)
        else programConflict("Activate the program and wait for its start date before starting a workout")

    fun activate(at: Instant, counts: WorkoutCounts): DomainResult<TrainingProgram> = when {
        closedAt != null -> programConflict("Program is closed")
        activatedAt != null -> DomainResult.success(this)
        counts.total == 0 -> programConflict("Add a workout before activating the program")
        else -> DomainResult.success(copy(activatedAt = at))
    }

    fun closeIfComplete(at: Instant, counts: WorkoutCounts): TrainingProgram {
        if (activatedAt == null || closedAt != null || counts.total == 0) return this
        if (counts.finished + counts.skipped != counts.total) return this
        return copy(closedAt = at, closureReason = "all_workouts_terminal")
    }

    fun close(at: Instant, reason: String, running: UUID?): DomainResult<TrainingProgram> = when {
        closureReason == "ended_early" && reason == closureReason -> DomainResult.success(this)
        activatedAt == null || closedAt != null -> programConflict("Program must be open")
        running != null -> DomainResult.failure(DomainError("program.workout_in_progress",
            "Finish the workout before closing the program", mapOf("workoutId" to running.toString())))
        else -> DomainResult.success(copy(closedAt = at, closureReason = reason))
    }

    companion object {
        fun draft(userId: String, title: String, start: LocalDate, weeks: Int, phases: List<ProgramPhase>): DomainResult<TrainingProgram> {
            if (title.trim().length !in 1..200 || weeks < 1 || phases.isEmpty() ||
                phases.any { it.title.trim().length !in 1..200 || it.durationWeeks < 1 } ||
                phases.sumOf { it.durationWeeks.toLong() } != weeks.toLong()) {
                return DomainResult.failure("program.plan.invalid", "Provide a title and phases covering every program week")
            }
            return DomainResult.success(TrainingProgram(UUID.randomUUID(), userId, title.trim(), start, weeks,
                phases.map { it.copy(title = it.title.trim()) }))
        }
    }
}

fun programConflict(message: String): DomainResult<Nothing> = DomainResult.failure("program.state.conflict", message)
fun missingProgram(): DomainResult<Nothing> = DomainResult.failure("program.not_found", "Program was not found")

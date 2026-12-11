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
    val startDate: LocalDate?,
    val durationWeeks: Int,
    val phases: List<ProgramPhase>,
    val activatedAt: Instant? = null,
    val schedule: ProgramSchedule = ProgramSchedule(),
) {
    fun status(): ProgramStatus = if (activatedAt == null) ProgramStatus.DRAFT else ProgramStatus.ACTIVE

    fun checkDate(date: LocalDate): DomainResult<Unit> =
        if (startDate == null || ChronoUnit.DAYS.between(startDate, date) in 0 until durationWeeks * 7L) DomainResult.success(Unit)
        else DomainResult.failure("program.date.invalid", "Workout date falls outside the program")

    fun checkStart(): DomainResult<Unit> =
        if (status() == ProgramStatus.ACTIVE) DomainResult.success(Unit)
        else programConflict("Activate the program before starting a workout")

    fun activate(at: Instant): DomainResult<TrainingProgram> = when {
        activatedAt != null -> DomainResult.success(this)
        schedule.weekdays.isEmpty() || schedule.templateIds.isEmpty() -> programConflict("Configure the workout schedule before activation")
        else -> DomainResult.success(copy(activatedAt = at))
    }

    fun returnToDraft(runningWorkout: UUID?): DomainResult<TrainingProgram> = when {
        status() != ProgramStatus.ACTIVE -> programConflict("Only an active program can be replaced")
        runningWorkout != null -> DomainResult.failure(DomainError(
            "program.workout_in_progress", "Finish the workout before replacing the program",
            mapOf("workoutId" to runningWorkout.toString()),
        ))
        else -> DomainResult.success(copy(activatedAt = null, startDate = null))
    }

    companion object {
        fun draft(userId: String, title: String, weeks: Int, phases: List<ProgramPhase>): DomainResult<TrainingProgram> {
            if (title.trim().length !in 1..200 || weeks < 1 || phases.isEmpty() ||
                phases.any { it.title.trim().length !in 1..200 || it.durationWeeks < 1 } ||
                phases.sumOf { it.durationWeeks.toLong() } != weeks.toLong()) {
                return DomainResult.failure("program.plan.invalid", "Provide a title and phases covering every program week")
            }
            return DomainResult.success(TrainingProgram(UUID.randomUUID(), userId, title.trim(), null, weeks,
                phases.map { it.copy(title = it.title.trim()) }))
        }
    }
}

fun programConflict(message: String): DomainResult<Nothing> = DomainResult.failure("program.state.conflict", message)
fun missingProgram(): DomainResult<Nothing> = DomainResult.failure("program.not_found", "Program was not found")

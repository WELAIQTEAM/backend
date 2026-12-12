package fitai.backend.core.domain.model.program

import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.map
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class ProgramPhase(val title: String, val durationWeeks: Int)
data class WorkoutCounts(val total: Int, val finished: Int, val skipped: Int)

data class ProgramReplacement(val oldProgramId: UUID, val newProgramId: UUID)

class TrainingProgram private constructor(
    val id: UUID,
    val userId: String,
    val title: String,
    val startDate: LocalDate?,
    val durationWeeks: Int,
    phases: List<ProgramPhase>,
    val activatedAt: Instant? = null,
    val schedule: ProgramSchedule = ProgramSchedule.empty,
    private val previouslyReplaced: Boolean = false,
) {
    val phases: List<ProgramPhase> = java.util.List.copyOf(phases)

    private fun updated(
        startDate: LocalDate? = this.startDate,
        activatedAt: Instant? = this.activatedAt,
        schedule: ProgramSchedule = this.schedule,
        previouslyReplaced: Boolean = this.previouslyReplaced,
    ) = TrainingProgram(id, userId, title, startDate, durationWeeks, phases, activatedAt, schedule, previouslyReplaced)

    fun configureSchedule(days: List<Int>, cycle: List<UUID>, available: Set<UUID>): DomainResult<TrainingProgram> {
        if (!available.containsAll(cycle)) {
            return DomainResult.failure("program.schedule.invalid", "Choose templates from this program")
        }
        return ProgramSchedule.create(days, cycle).map { updated(schedule = it) }
    }

    fun finishSetup(at: Instant): DomainResult<TrainingProgram> =
        if (previouslyReplaced && activatedAt == null) programConflict("Explicitly activate this previously replaced program to resume training")
        else activate(at)

    fun status(): ProgramStatus = if (activatedAt == null) ProgramStatus.DRAFT else ProgramStatus.ACTIVE

    fun checkRescheduleDate(date: LocalDate): DomainResult<Unit> =
        if (startDate == null || !date.isBefore(startDate)) DomainResult.success(Unit)
        else DomainResult.failure("program.date.invalid", "Workout date precedes the program start")

    fun checkStart(): DomainResult<Unit> =
        if (status() == ProgramStatus.ACTIVE) DomainResult.success(Unit)
        else programConflict("Activate the program before starting a workout")

    fun activate(at: Instant): DomainResult<TrainingProgram> = when {
        activatedAt != null -> DomainResult.success(this)
        schedule.weekdays.isEmpty() || schedule.templateIds.isEmpty() -> programConflict("Configure the workout schedule before activation")
        else -> DomainResult.success(updated(activatedAt = at))
    }

    fun returnToDraft(runningWorkout: UUID?): DomainResult<TrainingProgram> = when {
        status() != ProgramStatus.ACTIVE -> programConflict("Only an active program can be replaced")
        runningWorkout != null -> DomainResult.failure(DomainError(
            "program.workout_in_progress", "Finish the workout before replacing the program",
            mapOf("workoutId" to runningWorkout.toString()),
        ))
        else -> DomainResult.success(updated(activatedAt = null, startDate = null, previouslyReplaced = true))
    }

    companion object {
        internal fun restore(
            id: UUID, userId: String, title: String, startDate: LocalDate?, durationWeeks: Int,
            phases: List<ProgramPhase>, activatedAt: Instant?, schedule: ProgramSchedule, previouslyReplaced: Boolean,
        ): TrainingProgram {
            require(validPlan(title, durationWeeks, phases))
            return TrainingProgram(id, userId, title, startDate, durationWeeks, phases, activatedAt, schedule, previouslyReplaced)
        }

        private fun validPlan(title: String, weeks: Int, phases: List<ProgramPhase>) =
            title.trim().length in 1..200 && weeks > 0 && phases.isNotEmpty() &&
                phases.all { it.title.trim().length in 1..200 && it.durationWeeks > 0 } &&
                phases.sumOf { it.durationWeeks.toLong() } == weeks.toLong()

        fun draft(userId: String, title: String, weeks: Int, phases: List<ProgramPhase>): DomainResult<TrainingProgram> {
            if (!validPlan(title, weeks, phases)) {
                return DomainResult.failure("program.plan.invalid", "Provide a title and phases covering every program week")
            }
            return DomainResult.success(TrainingProgram(UUID.randomUUID(), userId, title.trim(), null, weeks,
                phases.map { it.copy(title = it.title.trim()) }))
        }
    }
}

fun programConflict(message: String): DomainResult<Nothing> = DomainResult.failure("program.state.conflict", message)
fun missingProgram(): DomainResult<Nothing> = DomainResult.failure("program.not_found", "Program was not found")

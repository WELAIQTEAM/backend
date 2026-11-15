package fitai.backend.core.domain.model.workout

import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.Entity
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.*

class ExerciseExecution(
    id: UUID,
    val plannedExerciseId: UUID?,
    val actualExerciseId: UUID?,
    val outcome: ExerciseOutcome,
    val position: Int?,
    val notes: String?,
    sets: List<SetExecution>,
) : Entity<UUID>(id) {
    val sets: ImmutableList<SetExecution> = sets.toImmutableList()

    internal fun withRecordedSet(set: SetExecution): ExerciseExecution = copy(
        outcome = if (set.outcome == SetOutcome.PERFORMED) ExerciseOutcome.PERFORMED else outcome,
        sets = sets + set,
    )

    internal fun validateSetCorrection(
        current: SetExecution,
        values: SetValues,
        workoutFinished: Boolean
    ): DomainResult<Unit> {
        val othersPerformed = sets.any { it.id != current.id && it.outcome == SetOutcome.PERFORMED }
        if (workoutFinished && current.outcome == SetOutcome.PERFORMED &&
            values.outcome == SetOutcome.SKIPPED && !othersPerformed
        ) {
            return DomainResult.failure("workout.finished.last_set", "Finished exercise needs a performed set")
        }
        return DomainResult.Success(Unit)
    }

    internal fun withUpdatedSet(updated: SetExecution, workoutFinished: Boolean): ExerciseExecution {
        val othersPerformed = sets.any { it.id != updated.id && it.outcome == SetOutcome.PERFORMED }
        val newOutcome = when {
            updated.outcome == SetOutcome.PERFORMED -> ExerciseOutcome.PERFORMED
            !othersPerformed && !workoutFinished -> ExerciseOutcome.PENDING
            else -> outcome
        }
        return copy(outcome = newOutcome, sets = sets.map { if (it.id == updated.id) updated else it })
    }

    internal fun withoutSet(setId: UUID): ExerciseExecution {
        val remaining = sets.filterNot { it.id == setId }
        return copy(
            outcome = if (remaining.any { it.outcome == SetOutcome.PERFORMED }) ExerciseOutcome.PERFORMED else ExerciseOutcome.PENDING,
            sets = remaining,
        )
    }

    internal fun copy(
        plannedExerciseId: UUID? = this.plannedExerciseId,
        actualExerciseId: UUID? = this.actualExerciseId,
        outcome: ExerciseOutcome = this.outcome,
        position: Int? = this.position,
        notes: String? = this.notes,
        sets: List<SetExecution> = this.sets,
    ): ExerciseExecution = ExerciseExecution(
        id,
        plannedExerciseId,
        actualExerciseId,
        outcome,
        position,
        notes,
        sets,
    )
}

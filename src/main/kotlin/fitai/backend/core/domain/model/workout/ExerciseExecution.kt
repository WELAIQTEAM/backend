package fitai.backend.core.domain.model.workout

import fitai.backend.shared.domain.Entity
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.UUID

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

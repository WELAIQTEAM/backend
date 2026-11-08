package fitai.backend.core.domain.model.workout

import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.Entity
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.UUID

/** A planned superset belongs to a workout and cannot be changed independently. */
class PlannedSuperset private constructor(
    id: UUID,
    exercises: List<PlannedExercise>
) : Entity<UUID>(id) {
    val exercises: ImmutableList<PlannedExercise> = exercises.toImmutableList()

    companion object {
        internal fun create(id: UUID, exercises: List<PlannedExercise>): DomainResult<PlannedSuperset> {
            if (exercises.size < 2) {
                return DomainResult.failure("workout.superset.too_small", "A superset needs at least two exercises")
            }
            if (exercises.map { it.sets.size }.distinct().size != 1) {
                return DomainResult.failure(
                    "workout.superset.set_count",
                    "Superset exercises must have the same number of sets"
                )
            }
            return DomainResult.Success(PlannedSuperset(id, exercises))
        }
    }
}


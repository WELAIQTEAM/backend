package fitai.backend.core.domain.model.workout

import fitai.backend.shared.domain.Entity
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.UUID

class PlannedExercise(
    id: UUID,
    val exerciseId: UUID,
    val position: Int,
    val notes: String?,
    sets: List<PlannedSet>,
) : Entity<UUID>(id) {
    val sets: ImmutableList<PlannedSet> = sets.toImmutableList()
}

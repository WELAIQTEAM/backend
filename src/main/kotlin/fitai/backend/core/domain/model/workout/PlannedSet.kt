package fitai.backend.core.domain.model.workout

import fitai.backend.shared.domain.Entity
import java.util.UUID

class PlannedSet(
    id: UUID,
    val plannedExerciseId: UUID,
    val position: Int,
    val kind: SetKind,
    val targets: PlannedSetTargets,
) : Entity<UUID>(id)

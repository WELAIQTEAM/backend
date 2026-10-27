package fitai.backend.core.domain.model.workout

import fitai.backend.shared.domain.Entity
import java.util.UUID

class SetExecution(
    id: UUID,
    val plannedSetId: UUID?,
    val outcome: SetOutcome,
    val position: Int?,
    val kind: SetKind?,
    val actualValues: PerformedSetValues?,
) : Entity<UUID>(id)

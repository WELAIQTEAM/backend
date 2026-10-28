package fitai.backend.core.domain.model.exercise.input

import java.math.BigDecimal

data class MuscleProfileInput(val muscleId: Int, val profileKind: String, val displayPercentage: BigDecimal)
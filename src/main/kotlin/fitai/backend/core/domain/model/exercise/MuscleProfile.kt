package fitai.backend.core.domain.model.exercise

import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.ValueObject
import java.math.BigDecimal

class MuscleProfile private constructor(
    val muscleId: Int,
    val profileKind: MuscleProfileKind,
    val displayPercentage: BigDecimal,
) : ValueObject() {
    override fun equalityComponents(): List<Any?> = listOf(
        muscleId,
        profileKind,
        displayPercentage.stripTrailingZeros(),
    )

    companion object {
        fun create(muscleId: Int, profileKind: String, displayPercentage: BigDecimal): DomainResult<MuscleProfile> {
            if (muscleId <= 0) {
                return DomainResult.failure(
                    DomainError("exercise.muscle_id.invalid", "muscle ID must be positive")
                )
            }
            val kind = MuscleProfileKind.fromWire(profileKind)
                ?: return DomainResult.failure(
                    DomainError("exercise.profile_kind.invalid", "Invalid profile_kind")
                )

            if (displayPercentage < BigDecimal.ZERO || displayPercentage > BigDecimal(100) || displayPercentage.scale() > 2) {
                return DomainResult.failure(
                    DomainError(
                        "exercise.display_percentage.invalid",
                        "display_percentage must be 0–100 with at most two decimals",
                    )
                )
            }
            return DomainResult.success(MuscleProfile(muscleId, kind, displayPercentage))
        }
    }
}

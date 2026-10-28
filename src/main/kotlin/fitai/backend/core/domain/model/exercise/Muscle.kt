package fitai.backend.core.domain.model.exercise

import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.Entity

data class MuscleInput(val id: Int, val name: String, val parentMuscleId: Int?)

class Muscle private constructor(
    id: Int,
    val name: String,
    val parentMuscleId: Int?,
) : Entity<Int>(id) {
    companion object {
        fun create(input: MuscleInput): DomainResult<Muscle> {
            if (input.id <= 0) return DomainResult.failure(
                DomainError(
                    "muscle.id.invalid",
                    "muscle ID must be positive"
                )
            )
            if (input.name.isEmpty() || input.name.length > 200) {
                return DomainResult.failure(
                    DomainError("muscle.name.invalid", "muscle name length must be 1–200")
                )
            }
            if (input.parentMuscleId != null && input.parentMuscleId <= 0) {
                return DomainResult.failure(
                    DomainError(
                        "muscle.parent_id.invalid",
                        "parent muscle ID must be positive"
                    )
                )
            }
            if (input.parentMuscleId == input.id) {
                return DomainResult.failure(
                    DomainError("muscle.parent_id.self", "Muscle hierarchy contains a cycle")
                )
            }
            return DomainResult.success(Muscle(input.id, input.name, input.parentMuscleId))
        }
    }
}

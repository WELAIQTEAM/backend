package fitai.backend.core.domain.model.exercise

import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.Entity

data class CategoryInput(val id: Int, val name: String, val parentCategoryId: Int?)

class ExerciseCategory private constructor(
    id: Int,
    val name: String,
    val parentCategoryId: Int?,
) : Entity<Int>(id) {
    companion object {
        fun create(input: CategoryInput): DomainResult<ExerciseCategory> {
            if (input.id <= 0) return DomainResult.failure(
                DomainError(
                    "category.id.invalid",
                    "category ID must be positive"
                )
            )
            if (input.name.isEmpty() || input.name.length > 200) {
                return DomainResult.failure(
                    DomainError("category.name.invalid", "category name length must be 1–200")
                )
            }
            if (input.parentCategoryId != null && input.parentCategoryId <= 0) {
                return DomainResult.failure(
                    DomainError(
                        "category.parent_id.invalid",
                        "parent category ID must be positive"
                    )
                )
            }
            if (input.parentCategoryId == input.id) {
                return DomainResult.failure(
                    DomainError(
                        "category.parent_id.self",
                        "Category hierarchy contains a cycle"
                    )
                )
            }
            return DomainResult.success(ExerciseCategory(input.id, input.name, input.parentCategoryId))
        }
    }
}

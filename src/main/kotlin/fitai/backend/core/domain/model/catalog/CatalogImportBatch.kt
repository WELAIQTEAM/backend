package fitai.backend.core.domain.model.catalog

import fitai.backend.core.domain.model.exercise.CategoryInput
import fitai.backend.core.domain.model.exercise.Exercise
import fitai.backend.core.domain.model.exercise.ExerciseCategory
import fitai.backend.core.domain.model.exercise.Muscle
import fitai.backend.core.domain.model.exercise.MuscleInput
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult

/** Rules that involve more than one catalog entity belong to the import batch. */
class CatalogImportBatch private constructor(
    val categories: List<ExerciseCategory>,
    val muscles: List<Muscle>,
    val exercises: List<Exercise>,
) {
    companion object {
        fun create(
            categoryInputs: List<CategoryInput>,
            muscleInputs: List<MuscleInput>,
            exercises: List<Exercise>,
        ): DomainResult<CatalogImportBatch> {
            fun failure(code: String, message: String) = DomainResult.failure(DomainError("catalog.$code", message))
            if (exercises.isEmpty() || exercises.size > 1000) {
                return failure("exercises.count", "exercises must contain 1–1000 items")
            }

            val categories = mutableListOf<ExerciseCategory>()
            for (input in categoryInputs) {
                when (val result = ExerciseCategory.create(input)) {
                    is DomainResult.Success -> categories += result.value
                    is DomainResult.Failure -> return result
                }
            }
            val muscles = mutableListOf<Muscle>()
            for (input in muscleInputs) {
                when (val result = Muscle.create(input)) {
                    is DomainResult.Success -> muscles += result.value
                    is DomainResult.Failure -> return result
                }
            }

            if (categories.map { it.id }.distinct().size != categories.size) return failure("category.duplicate", "Duplicate category ID in catalog import")
            if (muscles.map { it.id }.distinct().size != muscles.size) return failure("muscle.duplicate", "Duplicate muscle ID in catalog import")
            if (exercises.map { it.id }.distinct().size != exercises.size) return failure("exercise.duplicate", "Duplicate exercise ID in catalog import")
            val sourceIds = exercises.mapNotNull { it.sourceId }
            if (sourceIds.distinct().size != sourceIds.size) return failure("exercise_source.duplicate", "Duplicate exercise source ID in catalog import")

            if (containsCycle(categories.associate { it.id to it.parentCategoryId })) {
                return failure("category.cycle", "Category hierarchy contains a cycle")
            }
            if (containsCycle(muscles.associate { it.id to it.parentMuscleId })) {
                return failure("muscle.cycle", "Muscle hierarchy contains a cycle")
            }
            return DomainResult.success(CatalogImportBatch(categories.toList(), muscles.toList(), exercises.toList()))
        }

        private fun containsCycle(parents: Map<Int, Int?>): Boolean {
            for (start in parents.keys) {
                val seen = mutableSetOf<Int>()
                var current: Int? = start
                while (current != null && current in parents) {
                    if (!seen.add(current)) return true
                    current = parents[current]
                }
            }
            return false
        }
    }
}

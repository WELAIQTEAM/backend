package fitai.backend.core.application.commands.catalog

import io.swagger.v3.oas.annotations.media.Schema

import java.math.BigDecimal
import java.util.UUID

data class CatalogImportCommand(
    val categories: List<CategoryImport> = emptyList(),
    val muscles: List<MuscleImport> = emptyList(),
    val exercises: List<ExerciseImport>,
)

data class CategoryImport(
    val id: Int,
    val name: String,
    val parentCategoryId: Int? = null
)

data class MuscleImport(
    val id: Int,
    val name: String,
    val parentMuscleId: Int? = null
)

data class ExerciseImport(
    val id: UUID? = null,
    val sourceId: Int? = null,
    val categoryId: Int,
    val name: String,
    val measurementType: String,
    val description: String? = null,
    val warning: String? = null,
    val instructionText: String? = null,
    val imgUrl: String? = null,
    val videoUrl: String? = null,
    val muscles: List<ExerciseMuscleImport> = emptyList(),
    val alternativeIds: List<UUID> = emptyList(),
    val alternativeSourceIds: List<Int> = emptyList(),
)

data class ExerciseMuscleImport(
    val muscleId: Int,
    val profileKind: String,
    val displayPercentage: BigDecimal
)

data class CatalogImportResult(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val created: Int, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val updated: Int)

class CatalogRuleViolation(message: String) : RuntimeException(message)

class CatalogConflict(message: String) : RuntimeException(message)

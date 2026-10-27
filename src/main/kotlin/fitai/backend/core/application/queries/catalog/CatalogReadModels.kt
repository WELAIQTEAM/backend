package fitai.backend.core.application.queries.catalog

import java.math.BigDecimal
import java.util.UUID

data class CategoryView(val id: Int, val parentCategoryId: Int?, val name: String)
data class MuscleView(val id: Int, val parentMuscleId: Int?, val name: String)
data class ExerciseSummaryView(
    val id: UUID, val name: String, val categoryId: Int, val measurementType: String, val imgUrl: String?,
)
data class ExerciseMuscleView(val muscleId: Int, val profileKind: String, val displayPercentage: BigDecimal)
data class ExerciseDetailView(
    val id: UUID, val name: String, val categoryId: Int, val measurementType: String, val imgUrl: String?,
    val sourceId: Int?, val description: String?, val warning: String?, val instructionText: String?,
    val videoUrl: String?, val muscles: List<ExerciseMuscleView>,
)
data class ExerciseAlternativeView(val id: UUID, val name: String, val measurementType: String, val position: Int)
data class ExerciseSearch(
    val query: String?, val categoryId: Int?, val muscleId: Int?, val measurementType: String?,
    val limit: Int, val offset: Int,
)

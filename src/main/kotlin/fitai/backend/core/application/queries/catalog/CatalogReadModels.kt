package fitai.backend.core.application.queries.catalog

import com.fasterxml.jackson.annotation.JsonInclude
import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.util.*

@JsonInclude(JsonInclude.Include.NON_NULL)
data class CategoryView(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    val id: Int,
    @field:Schema(
        requiredMode = Schema.RequiredMode.NOT_REQUIRED,
        nullable = true
    )
    val parentCategoryId: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val name: String
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class MuscleView(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: Int,
    @field:Schema(
        requiredMode = Schema.RequiredMode.NOT_REQUIRED,
        nullable = true
    ) val parentMuscleId: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val name: String
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ExerciseSummaryView(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val name: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val categoryId: Int,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val measurementType: String,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val imgUrl: String?,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ExerciseMuscleView(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val muscleId: Int,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val profileKind: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val displayPercentage: BigDecimal
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ExerciseDetailView(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val name: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val categoryId: Int,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val measurementType: String,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val imgUrl: String?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val sourceId: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val description: String?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val warning: String?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val instructionText: String?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val videoUrl: String?,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val muscles: List<ExerciseMuscleView>,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ExerciseAlternativeView(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val name: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val measurementType: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val position: Int,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val categoryId: Int,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val categoryName: String,
    val imgUrl: String?,
    val primaryMuscle: String?,
    val equipment: String?,
)

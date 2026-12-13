package fitai.backend.core.domain.model.exercise.input

import java.util.UUID

data class ExerciseInput(
    val sourceId: Int?,
    val categoryId: Int,
    val name: String,
    val measurementType: String,
    val description: String?,
    val warning: String?,
    val instructionText: String?,
    val imgUrl: String?,
    val videoUrl: String?,
    val muscles: List<MuscleProfileInput>,
    val alternativeIds: List<UUID>,
    val alternativeSourceIds: List<Int>,
    val equipment: String? = null,
)



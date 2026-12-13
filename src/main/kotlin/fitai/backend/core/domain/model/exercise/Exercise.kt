package fitai.backend.core.domain.model.exercise

import fitai.backend.core.domain.model.exercise.input.ExerciseInput
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.Entity
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.UUID

/** An exercise owns its identity and validates every replacement of its state. */
class Exercise private constructor(
    id: UUID,
    val sourceId: Int?,
    val categoryId: Int,
    val name: ExerciseName,
    val measurementType: MeasurementType,
    val description: String?,
    val warning: String?,
    val instructionText: String?,
    val imgUrl: String?,
    val videoUrl: String?,
    val equipment: String?,
    val muscles: ImmutableList<MuscleProfile>,
    val alternativeIds: ImmutableList<UUID>,
    val alternativeSourceIds: ImmutableList<Int>,
) : Entity<UUID>(id) {
    fun update(input: ExerciseInput): DomainResult<Exercise> =
        create(id, input.copy(sourceId = input.sourceId ?: sourceId))

    companion object {
        fun create(
            id: UUID? = null,
            input: ExerciseInput
        ): DomainResult<Exercise> {
            fun failure(code: String, message: String) = DomainResult.failure(DomainError("exercise.$code", message))

            val (sourceId, categoryId, name, measurementType, description, warning, instructionText, imgUrl, videoUrl, muscles, alternativeIds, alternativeSourceIds) = input
            if (id == null && sourceId == null) return failure(
                "identity.required", "Exercise needs id or source_id for repeatable imports"
            )
            if (sourceId != null && sourceId <= 0) return failure(
                "source_id.invalid", "exercise source ID must be positive"
            )
            if (categoryId <= 0) return failure("category_id.invalid", "category ID must be positive")
            val exerciseName = when (val result = ExerciseName.create(name)) {
                is DomainResult.Success -> result.value
                is DomainResult.Failure -> return result
            }
            val type = MeasurementType.fromWire(measurementType) ?: return failure(
                "measurement_type.invalid",
                "Invalid measurement_type"
            )
            if (alternativeIds.size != alternativeIds.toSet().size) return failure(
                "alternative_ids.duplicate", "Duplicate alternative ID in catalog import"
            )
            if (alternativeSourceIds.size != alternativeSourceIds.toSet().size) return failure(
                "alternative_source_ids.duplicate", "Duplicate alternative source ID in catalog import"
            )
            if (alternativeSourceIds.any { it <= 0 }) return failure(
                "alternative_source_ids.invalid", "alternative source ID must be positive"
            )

            val profiles = mutableListOf<MuscleProfile>()
            for ((muscleId, profileKind, displayPercentage) in muscles) {
                val profile = when (val result = MuscleProfile.create(muscleId, profileKind, displayPercentage)) {
                    is DomainResult.Success -> result.value
                    is DomainResult.Failure -> return result
                }
                if (profiles.any { it.muscleId == profile.muscleId && it.profileKind == profile.profileKind }) {
                    return failure("muscle_profile.duplicate", "Duplicate muscle profile in catalog import")
                }
                profiles += profile
            }

            val exercise = Exercise(
                id = id ?: UUID.randomUUID(),
                sourceId = sourceId,
                categoryId = categoryId,
                name = exerciseName,
                measurementType = type,
                description = description,
                warning = warning,
                instructionText = instructionText,
                imgUrl = imgUrl,
                videoUrl = videoUrl,
                equipment = input.equipment?.trim()?.ifBlank { null },
                muscles = profiles.toImmutableList(),
                alternativeIds = alternativeIds.toImmutableList(),
                alternativeSourceIds = alternativeSourceIds.toImmutableList(),
            )
            return DomainResult.success(exercise)
        }
    }
}
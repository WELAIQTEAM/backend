package fitai.backend.core.domain.catalog

import fitai.backend.core.domain.model.catalog.Exercise
import fitai.backend.core.domain.model.catalog.ExerciseDefinition
import fitai.backend.core.domain.model.catalog.MeasurementType
import fitai.backend.core.domain.model.catalog.MuscleProfileInput
import fitai.backend.core.domain.model.catalog.MuscleProfileKind
import fitai.backend.shared.domain.DomainResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.util.UUID

class ExerciseTest {
    private fun create(
        sourceId: Int? = 53001,
        measurementType: String = "reps_weight",
        muscles: List<MuscleProfileInput> = listOf(MuscleProfileInput(52001, "overview", BigDecimal("80.50"))),
    ) = Exercise.create(definition = definition(sourceId, measurementType, muscles))

    private fun definition(
        sourceId: Int? = 53001,
        measurementType: String = "reps_weight",
        muscles: List<MuscleProfileInput> = listOf(MuscleProfileInput(52001, "overview", BigDecimal("80.50"))),
    ) = ExerciseDefinition(
        sourceId = sourceId,
        categoryId = 51001,
        name = "Row",
        measurementType = measurementType,
        description = null,
        warning = null,
        instructionText = null,
        imgUrl = null,
        videoUrl = null,
        muscles = muscles,
        alternativeIds = emptyList(),
        alternativeSourceIds = emptyList(),
    )

    @Test
    fun `create returns valid domain exercise with typed values`() {
        val result = assertInstanceOf(DomainResult.Success::class.java, create())
        val exercise = result.value as Exercise
        assertEquals(53001, exercise.sourceId)
        assertEquals(4, exercise.id.version())
        assertEquals(MeasurementType.REPS_WEIGHT, exercise.measurementType)
        assertEquals(MuscleProfileKind.OVERVIEW, exercise.muscles.single().profileKind)
        assertEquals(BigDecimal("80.50"), exercise.muscles.single().displayPercentage)
    }

    @Test
    fun `update retains aggregate identity and existing source ID`() {
        val original = (create() as DomainResult.Success).value
        val updated = (original.update(definition(sourceId = null).copy(name = "Seated row")) as DomainResult.Success).value

        assertEquals(original.id, updated.id)
        assertEquals(original.sourceId, updated.sourceId)
        assertEquals("Seated row", updated.name.value)
    }

    @Test
    fun `create returns domain errors for invalid identity type and muscle profile`() {
        assertEquals("exercise.identity.required", (create(sourceId = null) as DomainResult.Failure).error.code)
        assertEquals("exercise.measurement_type.invalid", (create(measurementType = "weight") as DomainResult.Failure).error.code)
        assertEquals("exercise.muscle_profile.duplicate", (create(muscles = listOf(
            MuscleProfileInput(52001, "overview", BigDecimal(80)),
            MuscleProfileInput(52001, "overview", BigDecimal(60)),
        )) as DomainResult.Failure).error.code)
    }
}

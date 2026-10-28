package fitai.backend.core.ports.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import java.util.UUID

/** Catalog information needed to validate workout commands. */
interface WorkoutExerciseCatalog {
    fun measurementType(exerciseId: UUID): MeasurementType?
}

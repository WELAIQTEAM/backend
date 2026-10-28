package fitai.backend.adapters.out.postgres.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.core.ports.workout.WorkoutExerciseCatalog
import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class PostgresWorkoutExerciseCatalog(private val em: EntityManager) : WorkoutExerciseCatalog {
    override fun measurementType(exerciseId: UUID): MeasurementType? {
        val wireValue = em.createNativeQuery("select measurement_type from exercises where id = :id", String::class.java)
            .setParameter("id", exerciseId)
            .resultList.firstOrNull() as? String ?: return null
        return MeasurementType.fromWire(wireValue)
    }
}

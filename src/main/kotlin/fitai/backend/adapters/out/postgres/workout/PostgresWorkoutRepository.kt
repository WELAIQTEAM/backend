package fitai.backend.adapters.out.postgres.workout

import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.core.ports.workout.WorkoutRepository
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
class PostgresWorkoutRepository(private val em: EntityManager) : WorkoutRepository {
    @Transactional(propagation = Propagation.MANDATORY)
    override fun findInProgress(userId: String): Workout? = em.createQuery(
        "select w from WorkoutJpaEntity w where w.userId = :userId and w.startedAt is not null and w.finishedAt is null order by w.startedAt",
        WorkoutJpaEntity::class.java,
    ).setParameter("userId", userId)
        .setLockMode(LockModeType.PESSIMISTIC_READ)
        .setMaxResults(1)
        .resultList.firstOrNull()?.toDomain()

    /** The application transaction keeps the lock through the domain operation and save. */
    @Transactional(propagation = Propagation.MANDATORY)
    override fun findForUpdate(userId: String, workoutId: UUID): Workout? = em.createQuery(
        "select w from WorkoutJpaEntity w where w.id = :id and w.userId = :userId",
        WorkoutJpaEntity::class.java,
    ).setParameter("id", workoutId)
        .setParameter("userId", userId)
        .setLockMode(LockModeType.PESSIMISTIC_WRITE)
        .resultList.firstOrNull()?.toDomain()

    @Transactional(propagation = Propagation.MANDATORY)
    override fun save(workout: Workout) {
        val row = em.find(WorkoutJpaEntity::class.java, workout.id, LockModeType.PESSIMISTIC_WRITE)
            ?: WorkoutJpaEntity(workout.id, workout.userId, workout.title, workout.scheduledDate,
                workout.startedAt, workout.finishedAt, workout.notes).also(em::persist)
        require(row.userId == workout.userId) { "Workout belongs to another user" }
        row.updateFrom(workout, em)
        em.flush()
    }

    @Transactional(propagation = Propagation.MANDATORY)
    override fun delete(workout: Workout) {
        require(workout.canDelete()) { "Workout cannot be deleted" }
        val row = em.find(WorkoutJpaEntity::class.java, workout.id, LockModeType.PESSIMISTIC_WRITE)
            ?: return

        require(row.userId == workout.userId) { "Workout belongs to another user" }
        row.executions.clear()
        em.flush()
        row.plannedExercises.clear()
        em.flush()
        row.supersets.clear()
        em.flush()
        em.remove(row)
        em.flush()
    }
}

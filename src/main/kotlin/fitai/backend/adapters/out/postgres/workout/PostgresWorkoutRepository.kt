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
class PostgresWorkoutRepository(
    private val em: EntityManager,
    private val workoutJpaRepository: WorkoutJpaRepository,
) : WorkoutRepository {
    @Transactional(propagation = Propagation.MANDATORY)
    override fun findInProgress(userId: String): Workout? =
        workoutJpaRepository.findFirstByUserIdAndStartedAtIsNotNullAndFinishedAtIsNullOrderByStartedAt(userId)?.toDomain()

    /** The application transaction keeps the lock through the domain operation and save. */
    @Transactional(propagation = Propagation.MANDATORY)
    override fun findForUpdate(userId: String, workoutId: UUID): Workout? =
        workoutJpaRepository.findWithLockByIdAndUserId(workoutId, userId)?.toDomain()

    @Transactional(propagation = Propagation.MANDATORY)
    override fun save(workout: Workout) {
        val row = em.find(WorkoutJpaEntity::class.java, workout.id, LockModeType.PESSIMISTIC_WRITE)
            ?: WorkoutJpaEntity(workout.id, workout.programId, workout.skippedAt, workout.userId, workout.title, workout.scheduledDate,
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

package fitai.backend.adapters.out.postgres.workout

import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.core.ports.workout.RecordedWorkoutStart
import fitai.backend.core.ports.workout.WorkoutRepository
import org.springframework.jdbc.core.JdbcTemplate
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
class PostgresWorkoutRepository(
    private val jdbc: JdbcTemplate,
    private val em: EntityManager,
    private val workoutJpaRepository: WorkoutJpaRepository,
) : WorkoutRepository {
    override fun findStart(userId: String, key: UUID): RecordedWorkoutStart? =
        jdbc.query("""
            select id, start_signature from workouts where user_id = ? and start_key = ?
            union all
            select null::uuid, start_signature from discarded_workout_starts where user_id = ? and start_key = ?
        """, { row, _ ->
            RecordedWorkoutStart(row.getObject("id", UUID::class.java), row.getString("start_signature"))
        }, userId, key, userId, key).singleOrNull()

    override fun recordStart(workoutId: UUID, key: UUID, signature: String) {
        check(jdbc.update("update workouts set start_key = ?, start_signature = ? where id = ?", key, signature, workoutId) == 1)
    }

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
        val row = em.find(WorkoutJpaEntity::class.java, workout.id, LockModeType.PESSIMISTIC_WRITE)
            ?: return

        require(row.userId == workout.userId) { "Workout belongs to another user" }
        jdbc.update("""
            insert into discarded_workout_starts(user_id, start_key, start_signature, program_id)
            select user_id, start_key, start_signature, program_id from workouts where id = ? and start_key is not null
        """, workout.id)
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

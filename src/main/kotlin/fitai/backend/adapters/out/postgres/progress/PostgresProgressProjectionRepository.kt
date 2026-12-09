package fitai.backend.adapters.out.postgres.progress

import fitai.backend.core.domain.model.progress.WorkoutProgress
import fitai.backend.core.ports.progress.ProgressProjectionRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.sql.Timestamp

@Repository
class PostgresProgressProjectionRepository(private val jdbc: JdbcTemplate) : ProgressProjectionRepository {
    @Transactional(propagation = Propagation.MANDATORY)
    override fun delete(userId: String, workoutId: java.util.UUID) {
        jdbc.update("delete from progress_exercise_sets where user_id = ? and workout_id = ?", userId, workoutId)
        jdbc.update("delete from progress_exercise_workouts where user_id = ? and workout_id = ?", userId, workoutId)
    }

    @Transactional(propagation = Propagation.MANDATORY)
    override fun replace(progress: WorkoutProgress) {
        delete(progress.userId, progress.workoutId)
        if (progress.sets.isNotEmpty()) {
            jdbc.batchUpdate(
                """insert into progress_exercise_sets
                    (set_id, user_id, workout_id, exercise_id, workout_title, workout_started_at,
                     exercise_position, set_position, set_kind, weight_kg, reps, distance_m, duration_sec,
                     set_started_at, metric_type, metric_value)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""".trimIndent(),
                progress.sets, 200,
            ) { ps, set ->
                ps.setObject(1, set.setId)
                ps.setString(2, progress.userId)
                ps.setObject(3, progress.workoutId)
                ps.setObject(4, set.exerciseId)
                ps.setString(5, progress.workoutTitle)
                ps.setTimestamp(6, Timestamp.from(progress.workoutStartedAt))
                ps.setInt(7, set.exercisePosition)
                ps.setInt(8, set.setPosition)
                ps.setString(9, set.setKind)
                ps.setBigDecimal(10, set.weightKg)
                ps.setObject(11, set.reps)
                ps.setBigDecimal(12, set.distanceM)
                ps.setObject(13, set.durationSec)
                ps.setTimestamp(14, set.startedAt?.let(Timestamp::from))
                ps.setString(15, set.metric.wireValue)
                ps.setBigDecimal(16, set.metricValue)
            }
        }
        if (progress.exercises.isNotEmpty()) {
            jdbc.batchUpdate(
                """insert into progress_exercise_workouts
                    (user_id, workout_id, exercise_id, workout_started_at, metric_type, metric_value, lifted_volume_kg)
                    values (?, ?, ?, ?, ?, ?, ?)""".trimIndent(),
                progress.exercises, 200,
            ) { ps, exercise ->
                ps.setString(1, progress.userId)
                ps.setObject(2, progress.workoutId)
                ps.setObject(3, exercise.exerciseId)
                ps.setTimestamp(4, Timestamp.from(progress.workoutStartedAt))
                ps.setString(5, exercise.metric.wireValue)
                ps.setBigDecimal(6, exercise.metricValue)
                ps.setBigDecimal(7, exercise.liftedVolumeKg)
            }
        }
    }
}

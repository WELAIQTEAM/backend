package fitai.backend.adapters.out.postgres.progress

import fitai.backend.core.application.queries.progress.*
import fitai.backend.core.ports.progress.ProgressReadRepository
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

@Repository
class PostgresProgressReadRepository(private val jdbc: NamedParameterJdbcTemplate) : ProgressReadRepository {
    private fun params(userId: String, range: ProgressRange): MutableMap<String, Any> = mutableMapOf(
        "user" to userId, "from" to Timestamp.from(Instant.ofEpochMilli(range.fromMs ?: range.toMs)),
        "to" to Timestamp.from(Instant.ofEpochMilli(range.toMs)),
    )
    private fun ResultSet.uuid(name: String): UUID = getObject(name, UUID::class.java)
    private fun ResultSet.millis(name: String): Long = getTimestamp(name).toInstant().toEpochMilli()
    private fun ResultSet.intOrNull(name: String): Int? = getObject(name, Integer::class.java)?.toInt()
    private fun ResultSet.optionalMillis(name: String): Long? = getTimestamp(name)?.toInstant()?.toEpochMilli()
    private fun row(rs: ResultSet) = ExerciseRow(rs.uuid("exercise_id"), rs.getString("name"), rs.getString("img_url"), rs.getString("metric_type"), rs.millis("last_at"))

    override fun firstWorkoutAt(userId: String): Long? = jdbc.query(
        "select min(workout_started_at) as first_at from progress_exercise_workouts where user_id = :user",
        mapOf("user" to userId), { rs, _ -> rs.optionalMillis("first_at") },
    ).single()

    override fun volumeBuckets(userId: String, range: ProgressRange): List<BigDecimal>? {
        val from = range.fromMs ?: return null
        val p = params(userId, range).apply { put("fromMs", from); put("spanMs", (range.toMs - from).coerceAtLeast(1)) }
        val buckets = MutableList(5) { BigDecimal.ZERO }
        val rows = jdbc.query("""
            select least(4, floor((extract(epoch from workout_started_at) * 1000 - :fromMs) * 5 / :spanMs)::int) as bucket,
                   sum(lifted_volume_kg) as volume
            from progress_exercise_workouts where user_id = :user and workout_started_at >= :from and workout_started_at <= :to
            group by bucket
        """.trimIndent(), p) { rs, _ -> rs.getInt("bucket") to rs.getBigDecimal("volume") }
        if (rows.isEmpty()) return null
        rows.forEach { (index, value) -> buckets[index.coerceIn(0, 4)] = value }
        return buckets
    }

    override fun bestExercises(userId: String, range: ProgressRange, limit: Int): List<ExerciseRow> {
        if (range.fromMs == null) return emptyList()
        val p = params(userId, range).apply { put("limit", limit) }
        return jdbc.query("""
            with ranked as (
              select exercise_id, metric_value, workout_started_at, workout_id,
                     row_number() over(partition by exercise_id order by workout_started_at, workout_id) as first_rank,
                     row_number() over(partition by exercise_id order by workout_started_at desc, workout_id desc) as last_rank,
                     count(*) over(partition by exercise_id) as n
              from progress_exercise_workouts
              where user_id = :user and workout_started_at >= :from and workout_started_at <= :to and metric_value > 0
            )
            select e.id as exercise_id, e.name, e.img_url, last.metric_type, last.last_at
            from ranked f join ranked l on f.exercise_id = l.exercise_id and l.last_rank = 1
            join exercises e on e.id = f.exercise_id
            join lateral (select p.metric_type, p.workout_started_at as last_at from progress_exercise_workouts p
                where p.user_id = :user and p.workout_id = l.workout_id and p.exercise_id = l.exercise_id) last on true
            where f.first_rank = 1 and f.n >= 2 and l.metric_value > f.metric_value
            order by (l.metric_value - f.metric_value) / f.metric_value desc, e.id asc limit :limit
        """.trimIndent(), p) { rs, _ -> row(rs) }
    }

    override fun exercisePage(userId: String, range: ProgressRange, key: ExercisePageKey?, limit: Int): List<ExerciseRow> {
        if (range.fromMs == null) return emptyList()
        val p = params(userId, range).apply { put("limit", limit); if (key != null) { put("keyAt", Timestamp.from(Instant.ofEpochMilli(key.lastAtMs))); put("keyId", key.exerciseId) } }
        val after = if (key == null) "" else "where (g.last_at < :keyAt or (g.last_at = :keyAt and g.exercise_id > :keyId))"
        return jdbc.query("""
            select g.exercise_id, e.name, e.img_url, g.metric_type, g.last_at from (
              select exercise_id, max(workout_started_at) as last_at, max(metric_type) as metric_type
              from progress_exercise_workouts where user_id = :user and workout_started_at >= :from and workout_started_at <= :to
              group by exercise_id
            ) g join exercises e on e.id = g.exercise_id $after order by g.last_at desc, g.exercise_id asc limit :limit
        """.trimIndent(), p) { rs, _ -> row(rs) }
    }

    override fun exercise(userId: String, range: ProgressRange, id: UUID): ExerciseRow? {
        val p = params(userId, range).apply { put("id", id) }
        return jdbc.query("""
            select e.id as exercise_id, e.name, e.img_url,
              coalesce(p.metric_type, case e.measurement_type when 'reps_weight' then 'weight' when 'distance_duration' then 'distance' when 'duration' then 'duration' else 'reps' end) as metric_type,
              coalesce(p.last_at, :to) as last_at
            from exercises e left join lateral (
              select metric_type, workout_started_at as last_at from progress_exercise_workouts
              where user_id = :user and exercise_id = e.id and workout_started_at >= :from and workout_started_at <= :to
              order by workout_started_at desc, workout_id desc limit 1
            ) p on true where e.id = :id
        """.trimIndent(), p) { rs, _ -> row(rs) }.firstOrNull()
    }

    override fun points(userId: String, range: ProgressRange, ids: List<UUID>): Map<UUID, List<MetricPoint>> {
        if (ids.isEmpty() || range.fromMs == null) return emptyMap()
        val p = params(userId, range).apply { put("ids", ids) }
        val rows = jdbc.query("""
            with ranked as (
              select exercise_id, workout_id, workout_started_at, metric_value,
                row_number() over(partition by exercise_id order by workout_started_at, workout_id) as rn,
                count(*) over(partition by exercise_id) as n,
                row_number() over(partition by exercise_id order by metric_value, workout_started_at, workout_id) as min_rank,
                row_number() over(partition by exercise_id order by metric_value desc, workout_started_at, workout_id) as max_rank
              from progress_exercise_workouts where user_id = :user and exercise_id in (:ids)
                and workout_started_at >= :from and workout_started_at <= :to and metric_value > 0
            ), candidates as (
              select *, row_number() over(partition by exercise_id order by
                case when rn = 1 or rn = n then 0 when min_rank = 1 or max_rank = 1 then 1
                     when rn = (n + 1) / 2 then 2 else 3 end,
                least(abs(rn - ((n + 3) / 4)), abs(rn - ((3 * n + 3) / 4))), rn) as selected_rank
              from ranked
            )
            select * from candidates where selected_rank <= 5
            order by exercise_id, workout_started_at, workout_id
        """.trimIndent(), p) { rs, _ -> MetricPoint(rs.uuid("exercise_id"), rs.uuid("workout_id"), rs.millis("workout_started_at"), rs.getBigDecimal("metric_value")) }
        return rows.groupBy { it.exerciseId }
    }

    override fun workoutCount(userId: String, range: ProgressRange, id: UUID): Long {
        if (range.fromMs == null) return 0
        val p = params(userId, range).apply { put("id", id) }
        return jdbc.queryForObject("select count(*) from progress_exercise_workouts where user_id = :user and exercise_id = :id and workout_started_at >= :from and workout_started_at <= :to", p, Long::class.java) ?: 0
    }

    override fun personalBest(userId: String, id: UUID): PersonalBest? = jdbc.query("""
        select * from progress_exercise_sets where user_id = :user and exercise_id = :id and metric_value > 0
        order by metric_value desc, coalesce(set_started_at, workout_started_at), workout_started_at, workout_id, exercise_position, set_position, set_id limit 1
    """.trimIndent(), mapOf("user" to userId, "id" to id)) { rs, _ ->
        PersonalBest(rs.uuid("workout_id"), rs.uuid("set_id"), rs.millis("workout_started_at"), rs.optionalMillis("set_started_at"),
            rs.getBigDecimal("metric_value"), rs.getBigDecimal("weight_kg"), rs.intOrNull("reps"), rs.intOrNull("duration_sec"), rs.getBigDecimal("distance_m"))
    }.firstOrNull()

    override fun sets(userId: String, range: ProgressRange, id: UUID, key: SetPageKey?, limit: Int): List<ExerciseSetView> {
        if (range.fromMs == null) return emptyList()
        val p = params(userId, range).apply {
            put("id", id); put("limit", limit)
            if (key != null) { put("keyAt", Timestamp.from(Instant.ofEpochMilli(key.atMs))); put("keyWorkout", key.workoutId); put("keyExercisePos", key.exercisePosition); put("keySetPos", key.setPosition); put("keySet", key.setId) }
        }
        val after = if (key == null) "" else "and (workout_started_at < :keyAt or (workout_started_at = :keyAt and (workout_id, exercise_position, set_position, set_id) > (:keyWorkout, :keyExercisePos, :keySetPos, :keySet)))"
        return jdbc.query("""
            select * from progress_exercise_sets where user_id = :user and exercise_id = :id
            and workout_started_at >= :from and workout_started_at <= :to $after
            order by workout_started_at desc, workout_id, exercise_position, set_position, set_id limit :limit
        """.trimIndent(), p) { rs, _ ->
            ExerciseSetView(rs.uuid("set_id"), rs.uuid("exercise_id"), rs.uuid("workout_id"), rs.getString("workout_title"),
                rs.millis("workout_started_at"), rs.getInt("exercise_position"), rs.getInt("set_position"), rs.getString("set_kind"),
                rs.optionalMillis("set_started_at"), rs.getBigDecimal("weight_kg"), rs.intOrNull("reps"), rs.intOrNull("duration_sec"), rs.getBigDecimal("distance_m"))
        }
    }
}

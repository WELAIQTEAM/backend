package fitai.backend.adapters.out.postgres.catalog

import fitai.backend.core.application.queries.catalog.*
import fitai.backend.core.ports.catalog.CatalogReadRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class PostgresCatalogReadRepository(private val jdbc: JdbcTemplate) : CatalogReadRepository {
    override fun exercisesByIds(ids: Collection<UUID>): List<ExerciseDetailView> {
        if (ids.isEmpty()) return emptyList()
        val namedJdbc = NamedParameterJdbcTemplate(jdbc)
        val params = mapOf("ids" to ids.distinct())
        val exercises = namedJdbc.query(
            "SELECT id, source_id, category_id, name, measurement_type, description, warning, instruction_text, img_url, video_url FROM exercises WHERE id IN (:ids)",
            params,
        ) { rs, _ -> ExerciseDetailView(
            rs.getObject("id", UUID::class.java), rs.getString("name"), rs.getInt("category_id"),
            rs.getString("measurement_type"), rs.getString("img_url"), rs.getObject("source_id") as Int?,
            rs.getString("description"), rs.getString("warning"), rs.getString("instruction_text"),
            rs.getString("video_url"), emptyList(),
        ) }
        val muscles = namedJdbc.query(
            "SELECT exercise_id, muscle_id, profile_kind, display_percentage FROM exercise_muscles WHERE exercise_id IN (:ids) ORDER BY muscle_id, profile_kind",
            params,
        ) { rs, _ -> rs.getObject("exercise_id", UUID::class.java) to ExerciseMuscleView(
            rs.getInt("muscle_id"), rs.getString("profile_kind"), rs.getBigDecimal("display_percentage"),
        ) }.groupBy({ it.first }, { it.second })
        val byId = exercises.associateBy { it.id }
        return ids.distinct().mapNotNull { id -> byId[id]?.copy(muscles = muscles[id].orEmpty()) }
    }

    override fun categories(): List<CategoryView> = jdbc.query(
        "SELECT id, parent_category_id, name FROM exercise_categories ORDER BY name",
        { rs, _ -> CategoryView(rs.getInt("id"), rs.getObject("parent_category_id") as Int?, rs.getString("name")) },
    )

    override fun muscles(): List<MuscleView> = jdbc.query(
        "SELECT id, parent_muscle_id, name FROM muscles ORDER BY name",
        { rs, _ -> MuscleView(rs.getInt("id"), rs.getObject("parent_muscle_id") as Int?, rs.getString("name")) },
    )

    override fun searchMuscles(query: String?, limit: Int): List<MuscleView> {
        val sql = StringBuilder("SELECT id, parent_muscle_id, name FROM muscles WHERE 1=1")
        val args = mutableListOf<Any>()
        if (!query.isNullOrBlank()) {
            sql.append(" AND name ILIKE ?")
            args += "%${query.trim()}%"
        }
        sql.append(" ORDER BY name, id LIMIT ?")
        args += limit
        return jdbc.query(
            sql.toString(),
            { rs, _ -> MuscleView(rs.getInt("id"), rs.getObject("parent_muscle_id") as Int?, rs.getString("name")) },
            *args.toTypedArray(),
        )
    }

    override fun exercises(search: SearchExercisesQuery): List<ExerciseSummaryView> {
        val sql = StringBuilder("SELECT e.id, e.name, e.category_id, e.measurement_type, e.img_url FROM exercises e WHERE 1=1")
        val args = mutableListOf<Any>()
        if (!search.query.isNullOrEmpty()) {
            sql.append(" AND e.name ILIKE ?")
            args += "%${search.query}%"
        }
        search.categoryId?.let { sql.append(" AND e.category_id = ?"); args += it }
        search.measurementType?.let { sql.append(" AND e.measurement_type = ?"); args += it }
        search.muscleId?.let {
            sql.append(" AND EXISTS (SELECT 1 FROM exercise_muscles em WHERE em.exercise_id = e.id AND em.muscle_id = ?)")
            args += it
        }
        sql.append(" ORDER BY e.name, e.id LIMIT ? OFFSET ?")
        args += search.limit
        args += search.offset
        return jdbc.query(sql.toString(), { rs, _ -> ExerciseSummaryView(
            rs.getObject("id", UUID::class.java), rs.getString("name"), rs.getInt("category_id"),
            rs.getString("measurement_type"), rs.getString("img_url"),
        ) }, *args.toTypedArray())
    }

    override fun exercise(id: UUID): ExerciseDetailView? {
        val row = jdbc.query(
            "SELECT id, source_id, category_id, name, measurement_type, description, warning, instruction_text, img_url, video_url FROM exercises WHERE id = ?",
            { rs, _ -> ExerciseDetailView(
                rs.getObject("id", UUID::class.java), rs.getString("name"), rs.getInt("category_id"),
                rs.getString("measurement_type"), rs.getString("img_url"), rs.getObject("source_id") as Int?,
                rs.getString("description"), rs.getString("warning"), rs.getString("instruction_text"),
                rs.getString("video_url"), emptyList(),
            ) }, id,
        ).firstOrNull() ?: return null
        val profiles = jdbc.query(
            "SELECT muscle_id, profile_kind, display_percentage FROM exercise_muscles WHERE exercise_id = ?",
            { rs, _ -> ExerciseMuscleView(
                rs.getInt("muscle_id"), rs.getString("profile_kind"), rs.getBigDecimal("display_percentage"),
            ) }, id,
        )
        return row.copy(muscles = profiles)
    }

    override fun alternatives(id: UUID): List<ExerciseAlternativeView>? {
        val exists = jdbc.query("SELECT 1 FROM exercises WHERE id = ?", { rs, _ -> rs.getInt(1) }, id).isNotEmpty()
        if (!exists) return null
        return jdbc.query(
            """SELECT e.id, e.name, e.measurement_type, a.position, e.category_id, c.name AS category_name,
                      e.img_url, e.equipment,
                      (SELECT m.name FROM exercise_muscles em JOIN muscles m ON m.id = em.muscle_id
                       WHERE em.exercise_id = e.id
                       ORDER BY (em.profile_kind = 'overview') DESC, em.display_percentage DESC, m.id
                       LIMIT 1) AS primary_muscle
               FROM exercise_alternatives a JOIN exercises e ON e.id = a.alternative_exercise_id
               JOIN exercise_categories c ON c.id = e.category_id
               WHERE a.exercise_id = ? ORDER BY a.position""",
            { rs, _ -> ExerciseAlternativeView(
                rs.getObject("id", UUID::class.java), rs.getString("name"),
                rs.getString("measurement_type"), rs.getInt("position"),
                rs.getInt("category_id"), rs.getString("category_name"), rs.getString("img_url"),
                rs.getString("primary_muscle"), rs.getString("equipment"),
            ) }, id,
        )
    }
}

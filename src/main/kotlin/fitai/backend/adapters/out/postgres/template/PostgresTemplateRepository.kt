package fitai.backend.adapters.out.postgres.template

import fitai.backend.core.domain.model.template.*
import fitai.backend.core.ports.template.TemplateRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.ObjectMapper
import java.sql.ResultSet
import java.util.UUID

@Repository
class PostgresTemplateRepository(private val jdbc: JdbcTemplate, private val mapper: ObjectMapper) : TemplateRepository {
    private fun template(rs: ResultSet, index: Int) = WorkoutTemplate(rs.getObject("id", UUID::class.java),
        rs.getObject("program_id", UUID::class.java), rs.getString("title"),
        mapper.readValue(rs.getString("exercises"), Array<TemplateExercise>::class.java).toList())

    override fun find(userId: String, id: UUID) = jdbc.query("""
        select t.* from workout_templates t join training_programs p on p.id=t.program_id
        where p.user_id=? and t.id=?
    """, ::template, userId, id).singleOrNull()

    override fun list(programId: UUID) = jdbc.query("select * from workout_templates where program_id=? order by created_at,id",
        ::template, programId)

    override fun save(template: WorkoutTemplate) {
        jdbc.update("""insert into workout_templates(id,program_id,title,exercises) values (?,?,?,?::jsonb)
            on conflict(id) do update set title=excluded.title, exercises=excluded.exercises""",
            template.id, template.programId, template.title, mapper.writeValueAsString(template.exercises))
    }

    override fun resolve(template: WorkoutTemplate): WorkoutTemplate {
        val sets = jdbc.query("""
            with last_run as (select id from workouts where template_id=? and finished_at is not null
                order by finished_at desc,id desc limit 1)
            select pe.template_exercise_id, ee.actual_exercise_id, ps.position, se.reps, se.weight_kg,
                   se.duration_sec, se.distance_m
            from last_run w join planned_exercises pe on pe.workout_id=w.id
            join planned_sets ps on ps.planned_exercise_id=pe.id
            join exercise_executions ee on ee.planned_exercise_id=pe.id
            join set_executions se on se.exercise_execution_id=ee.id and se.planned_set_id=ps.id
            where se.outcome='performed' and pe.template_exercise_id is not null
        """, { rs, _ ->
            PreviousSetKey(rs.getObject("template_exercise_id", UUID::class.java),
                rs.getObject("actual_exercise_id", UUID::class.java), rs.getInt("position")) to
                TemplateSet(rs.getObject("reps") as Int?, rs.getBigDecimal("weight_kg"),
                    rs.getObject("duration_sec") as Int?, rs.getBigDecimal("distance_m"))
        }, template.id).toMap()
        return template.withPreviousSets(sets)
    }
}

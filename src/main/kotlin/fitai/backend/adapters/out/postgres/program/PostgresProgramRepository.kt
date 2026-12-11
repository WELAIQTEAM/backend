package fitai.backend.adapters.out.postgres.program

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Repository
class PostgresProgramRepository(private val jdbc: JdbcTemplate, private val mapper: tools.jackson.databind.ObjectMapper) : ProgramRepository {
    override fun lockOwner(userId: String) =
        jdbc.queryForList("select id from users where id = ? for update", String::class.java, userId).isNotEmpty()

    private val select = """
        select p.*, f.title as phase_title, f.duration_weeks as phase_weeks
        from training_programs p join training_program_phases f on f.program_id = p.id
    """.trimIndent()

    private fun programs(where: String, vararg parameters: Any): List<TrainingProgram> {
        val rows = jdbc.query("$select where $where order by p.start_date desc, p.id, f.position",
            { rs: ResultSet, _: Int ->
                TrainingProgram(rs.getObject("id", UUID::class.java), rs.getString("user_id"), rs.getString("title"),
                    rs.getObject("start_date", LocalDate::class.java), rs.getInt("duration_weeks"),
                    listOf(ProgramPhase(rs.getString("phase_title"), rs.getInt("phase_weeks"))),
                    rs.getTimestamp("activated_at")?.toInstant(), rs.getTimestamp("closed_at")?.toInstant(),
                    rs.getString("closure_reason"), mapper.readValue(rs.getString("schedule"), ProgramSchedule::class.java))
            }, *parameters)
        return rows.groupBy { it.id }.values.map { group -> group.first().copy(phases = group.flatMap { it.phases }) }
    }

    override fun find(userId: String, id: UUID) = programs("p.user_id = ? and p.id = ?", userId, id).singleOrNull()
    override fun list(userId: String) = programs("p.user_id = ?", userId)

    override fun create(program: TrainingProgram) {
        jdbc.update("insert into training_programs(id,user_id,title,start_date,duration_weeks) values (?,?,?,?,?)",
            program.id, program.userId, program.title, program.startDate, program.durationWeeks)
        program.phases.forEachIndexed { index, phase ->
            jdbc.update("insert into training_program_phases(program_id,position,title,duration_weeks) values (?,?,?,?)",
                program.id, index, phase.title, phase.durationWeeks)
        }
    }

    override fun setStartDateIfAbsent(programId: UUID, date: LocalDate) {
        jdbc.update("update training_programs set start_date=? where id=? and start_date is null", date, programId)
    }

    override fun setSchedule(programId: UUID, schedule: ProgramSchedule) {
        jdbc.update("update training_programs set schedule=?::jsonb where id=?", mapper.writeValueAsString(schedule), programId)
    }

    override fun saveLifecycle(program: TrainingProgram) {
        jdbc.update("update training_programs set activated_at=?, closed_at=?, closure_reason=? where id=?",
            program.activatedAt?.let(Timestamp::from), program.closedAt?.let(Timestamp::from), program.closureReason, program.id)
    }

    override fun counts(id: UUID) = jdbc.queryForObject("""
        select count(*), count(finished_at), count(skipped_at) from workouts where program_id = ?
    """, { rs, _ -> WorkoutCounts(rs.getInt(1), rs.getInt(2), rs.getInt(3)) }, id)

    override fun running(id: UUID) = jdbc.queryForList(
        "select id from workouts where program_id=? and started_at is not null and finished_at is null order by id limit 1",
        UUID::class.java, id).firstOrNull()

    override fun skipScheduled(id: UUID, at: Instant) = jdbc.queryForList("""
        update workouts set skipped_at=? where program_id=? and started_at is null and skipped_at is null returning id
    """, UUID::class.java, Timestamp.from(at), id).filterNotNull()

    override fun replacement(userId: String, key: String) = jdbc.query(
        "select old_program_id,new_program_id from program_replacements where user_id=? and idempotency_key=?",
        { rs, _ -> ProgramReplacement(rs.getObject(1, UUID::class.java), rs.getObject(2, UUID::class.java)) }, userId, key).singleOrNull()

    override fun replacedBy(id: UUID) = jdbc.queryForList(
        "select new_program_id from program_replacements where old_program_id=?", UUID::class.java, id).singleOrNull()

    override fun recordReplacement(userId: String, key: String, replacement: ProgramReplacement, at: Instant) {
        jdbc.update("insert into program_replacements(user_id,idempotency_key,old_program_id,new_program_id,replaced_at) values (?,?,?,?,?)",
            userId, key, replacement.oldProgramId, replacement.newProgramId, Timestamp.from(at))
    }
}

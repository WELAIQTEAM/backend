package fitai.backend.adapters.out.postgres.program

import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramReadRepository
import fitai.backend.core.ports.program.ProgramWithCounts
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.shared.domain.getOrThrow
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Repository
class PostgresProgramRepository(private val jdbc: JdbcTemplate, private val mapper: tools.jackson.databind.ObjectMapper) : ProgramRepository, ProgramReadRepository {
    override fun lockOwner(userId: String) =
        jdbc.queryForList("select id from users where id = ? for update", String::class.java, userId).isNotEmpty()

    private data class StoredSchedule(val weekdays: List<Int> = emptyList(), val templateIds: List<UUID> = emptyList())

    private fun readProgram(rs: ResultSet): TrainingProgram {
        val stored = mapper.readValue(rs.getString("schedule"), StoredSchedule::class.java)
        val schedule = if (stored.weekdays.isEmpty() && stored.templateIds.isEmpty()) ProgramSchedule.empty
            else ProgramSchedule.create(stored.weekdays, stored.templateIds).getOrThrow()
        val titles = rs.getArray("titles").array as Array<*>
        val weeks = rs.getArray("weeks").array as Array<*>
        return TrainingProgram.restore(
            id = rs.getObject("id", UUID::class.java),
            userId = rs.getString("user_id"),
            title = rs.getString("title"),
            startDate = rs.getObject("start_date", LocalDate::class.java),
            durationWeeks = rs.getInt("duration_weeks"),
            phases = titles.indices.map { ProgramPhase(titles[it] as String, weeks[it] as Int) },
            activatedAt = rs.getTimestamp("activated_at")?.toInstant(),
            schedule = schedule,
            createdBy = rs.getString("created_by"),
            createdAt = rs.getTimestamp("created_at")?.toInstant(),
            previouslyReplaced = rs.getBoolean("previously_replaced"),
        )
    }

    private fun programs(preview: Boolean = false) = """
        select p.id, p.user_id, p.title, p.start_date, p.duration_weeks, p.activated_at, p.schedule,
               p.created_by, p.created_at, phases.*,
               ${if (preview) "left(p.original_prompt, 200)" else "null::text"} as preview,
               exists(select 1 from program_replacements r where r.old_program_id = p.id) as previously_replaced
        from training_programs p
        join lateral (
            select array_agg(f.title order by f.position) as titles,
                   array_agg(f.duration_weeks order by f.position) as weeks
            from training_program_phases f where f.program_id = p.id
        ) phases on phases.titles is not null
    """.trimIndent()

    override fun find(userId: String, id: UUID) = jdbc.query(
        "${programs()} where p.user_id = ? and p.id = ?", { rs, _ -> readProgram(rs) }, userId, id,
    ).singleOrNull()

    override fun list(userId: String, statuses: Set<ProgramStatus>, createdBy: String?): List<ProgramWithCounts> {
        val filter = when (statuses.singleOrNull()) {
            ProgramStatus.ACTIVE -> "and p.activated_at is not null"
            ProgramStatus.DRAFT -> "and p.activated_at is null"
            null -> ""
        }
        return jdbc.query("""
            select program.*, totals.*
            from (${programs(createdBy != null)} where p.user_id = ? $filter
                and (?::text is null or p.created_by = ?)) program
            cross join lateral (
                select count(*) as total, count(finished_at) as finished
                from workouts where program_id = program.id
            ) totals
            order by program.start_date desc, program.id
        """, { rs, _ ->
            ProgramWithCounts(readProgram(rs), WorkoutCounts(rs.getInt("total"), rs.getInt("finished")), rs.getString("preview"))
        }, userId, createdBy, createdBy)
    }

    override fun create(program: TrainingProgram, createdBy: String?, originalPrompt: String?): TrainingProgram {
        jdbc.update("insert into training_programs(id,user_id,title,start_date,duration_weeks,created_by,original_prompt) values (?,?,?,?,?,?,?)",
            program.id, program.userId, program.title, program.startDate, program.durationWeeks, createdBy, originalPrompt)
        program.phases.forEachIndexed { index, phase ->
            jdbc.update("insert into training_program_phases(program_id,position,title,duration_weeks) values (?,?,?,?)",
                program.id, index, phase.title, phase.durationWeeks)
        }
        return checkNotNull(find(program.userId, program.id))
    }

    override fun originalPrompt(userId: String, programId: UUID) = jdbc.query(
        "select original_prompt from training_programs where user_id=? and id=?",
        { rs, _ -> rs.getString(1) }, userId, programId).singleOrNull()

    private fun readChange(rs: ResultSet, row: Int) = ProgramChange(
        rs.getTimestamp("created_at").toInstant(), rs.getString("provider"),
        rs.getString("prompt"), rs.getString("summary"))

    override fun history(userId: String, programId: UUID) = jdbc.query("""
        select * from program_changes where user_id=? and program_id=? order by created_at desc, id desc
    """, ::readChange, userId, programId)

    override fun change(userId: String, programId: UUID, key: String) = jdbc.query("""
        select * from program_changes where user_id=? and program_id=? and idempotency_key=?
    """, ::readChange, userId, programId, key).singleOrNull()

    override fun recordChange(userId: String, programId: UUID, key: String, provider: String, prompt: String, summary: String) =
        jdbc.query("""
            insert into program_changes(user_id,program_id,idempotency_key,provider,prompt,summary)
            values (?,?,?,?,?,?) returning *
        """, ::readChange, userId, programId, key, provider, prompt, summary).single()

    override fun setStartDateIfAbsent(programId: UUID, date: LocalDate) {
        jdbc.update("update training_programs set start_date=? where id=? and start_date is null", date, programId)
    }

    override fun setSchedule(programId: UUID, schedule: ProgramSchedule) {
        jdbc.update("update training_programs set schedule=?::jsonb where id=?", mapper.writeValueAsString(schedule), programId)
    }

    override fun saveLifecycle(program: TrainingProgram) {
        jdbc.update("update training_programs set activated_at=?, start_date=? where id=?",
            program.activatedAt?.let(Timestamp::from), program.startDate, program.id)
    }

    override fun counts(id: UUID) = jdbc.queryForObject("""
        select count(*), count(finished_at) from workouts where program_id = ?
    """, { rs, _ -> WorkoutCounts(rs.getInt(1), rs.getInt(2)) }, id)

    override fun running(id: UUID) = jdbc.queryForList(
        "select id from workouts where program_id=? and finished_at is null order by id limit 1",
        UUID::class.java, id).firstOrNull()

    override fun replacement(userId: String, key: String) = jdbc.query(
        "select old_program_id,new_program_id from program_replacements where user_id=? and idempotency_key=?",
        { rs, _ -> ProgramReplacement(rs.getObject(1, UUID::class.java), rs.getObject(2, UUID::class.java)) }, userId, key).singleOrNull()

    override fun recordReplacement(userId: String, key: String, replacement: ProgramReplacement, at: Instant) {
        jdbc.update("insert into program_replacements(user_id,idempotency_key,old_program_id,new_program_id,replaced_at) values (?,?,?,?,?)",
            userId, key, replacement.oldProgramId, replacement.newProgramId, Timestamp.from(at))
    }
}

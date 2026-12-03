package fitai.backend.adapters.out.postgres.agent

import fitai.backend.core.ports.agent.AgentActivityRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant

@Repository
class PostgresAgentActivityRepository(private val jdbc: JdbcTemplate) : AgentActivityRepository {
    override fun record(userId: String, clientId: String, seenAt: Instant) {
        val timestamp = Timestamp.from(seenAt)
        jdbc.update(
            """
            INSERT INTO agent_activity (user_id, client_id, first_seen_at, last_seen_at)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (user_id, client_id) DO UPDATE SET
                first_seen_at = LEAST(agent_activity.first_seen_at, excluded.first_seen_at),
                last_seen_at = GREATEST(agent_activity.last_seen_at, excluded.last_seen_at)
            """.trimIndent(), userId, clientId, timestamp, timestamp,
        )
    }

    override fun lastSeenByClient(userId: String): Map<String, Instant> =
        jdbc.query("SELECT client_id, last_seen_at FROM agent_activity WHERE user_id = ?", { row, _ ->
            row.getString("client_id") to row.getTimestamp("last_seen_at").toInstant()
        }, userId).toMap()
}

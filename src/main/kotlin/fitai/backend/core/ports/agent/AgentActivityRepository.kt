package fitai.backend.core.ports.agent

import java.time.Instant

interface AgentActivityRepository {
    fun record(userId: String, clientId: String, seenAt: Instant)
    fun lastSeenByClient(userId: String): Map<String, Instant>
}

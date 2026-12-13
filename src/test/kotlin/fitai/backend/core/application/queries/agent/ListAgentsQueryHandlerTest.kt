package fitai.backend.core.application.queries.agent

import fitai.backend.core.ports.agent.AgentActivityRepository
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ListAgentsQueryHandlerTest {
    private val repository = object : AgentActivityRepository {
        override fun record(userId: String, clientId: String, seenAt: Instant) = error("Unexpected write")
        override fun lastSeenByClient(userId: String) =
            listOf("c1", "c2", "C1", "c1-extra", "g1", "g2").associateWith { Instant.EPOCH }
    }

    @Test
    fun `only exact configured Grok and Cursor IDs map to grok`() {
        val handler = ListAgentsQueryHandler(
            repository, emptyList(), emptyList(), emptyList(),
            grok = listOf("g1", " g2 "), cursor = listOf(" c1", "", "c2"),
        )
        val agents = handler.handle(ListAgentsQuery("owner"))
        assertEquals(
            mapOf("c1" to "grok", "c2" to "grok", "C1" to "other", "c1-extra" to "other", "g1" to "grok", "g2" to "grok"),
            agents.associate { it.clientId to it.provider },
        )
    }

    @Test
    fun `duplicate Cursor IDs fail fast even with surrounding spaces`() {
        assertFailsWith<IllegalArgumentException> {
            ListAgentsQueryHandler(repository, listOf("id"), emptyList(), emptyList(), emptyList(), listOf(" id "))
        }
    }
}

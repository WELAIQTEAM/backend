package fitai.backend.adapters.`in`.mcp

import fitai.backend.core.application.commands.agent.RecordAgentActivityHandler
import fitai.backend.core.ports.agent.AgentActivityRepository
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import java.time.Instant
import kotlin.test.assertTrue

class McpAgentActivityFilterTest {
    @Test
    fun `database failure still dispatches MCP call`() {
        var recorded = false
        val repository = object : AgentActivityRepository {
            override fun record(userId: String, clientId: String, seenAt: Instant) {
                recorded = true
                throw IllegalStateException("test storage outage")
            }
            override fun lastSeenByClient(userId: String): Map<String, Instant> = emptyMap()
        }
        val token = Jwt.withTokenValue("test").header("alg", "RS256").subject("user")
            .claim("client_id", "agent").build()
        val filter = McpAgentActivityFilter(RecordAgentActivityHandler(repository))
        var dispatched = false
        try {
            SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(token, emptyList())
            filter.doFilter(MockHttpServletRequest("POST", "/mcp"), MockHttpServletResponse()) { _, _ ->
                dispatched = true
            }
        } finally {
            SecurityContextHolder.clearContext()
        }
        assertTrue(recorded)
        assertTrue(dispatched)
    }
}

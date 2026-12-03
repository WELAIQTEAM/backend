package fitai.backend.adapters.`in`.http.agent

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.test.assertEquals

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "WORKOUT_INTEGRATION_DB_URL", matches = "jdbc:postgresql:.*")
@Transactional
class AgentApiIntegrationTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var jdbc: JdbcTemplate

    @Test
    fun `lists clients after authenticated MCP use and isolates users`() {
        val actor = jwt().jwt { it.subject(user).claim("client_id", "chat-client") }
        val list = "/api/v1/me/agents"
        mvc.perform(get(list)).andExpect(status().isUnauthorized)
        mvc.perform(get(list).with(actor)).andExpect(status().isOk)
            .andExpect(content().json("""{"agents":[]}""", org.springframework.test.json.JsonCompareMode.STRICT))
        fun toolsList() = post("/mcp").contentType("application/json").accept("application/json", "text/event-stream")
            .content("""{"jsonrpc":"2.0","id":1,"method":"tools/list"}""")
        mvc.perform(toolsList()).andExpect(status().isUnauthorized)
        fun activityRows() = jdbc.queryForObject("select count(*) from agent_activity where user_id = ?", Int::class.java, user)
        assertEquals(0, activityRows())
        repeat(2) { mvc.perform(toolsList().with(actor)).andExpect(status().isOk) }
        assertEquals(1, activityRows())
        mvc.perform(get(list).with(actor)).andExpect(jsonPath("$.agents[0].last_seen_at").isString)
            .andExpect(jsonPath("$.agents[0].provider").value("chatgpt"))
            .andExpect(jsonPath("$.agents[0].client_id").value("chat-client"))
        mvc.perform(toolsList().with(jwt().jwt { it.subject("another-user").claim("client_id", "unknown") }))
            .andExpect(status().isOk)
        mvc.perform(get(list).with(actor)).andExpect(jsonPath("$.agents.length()").value(1))
        mvc.perform(toolsList().with(jwt().jwt { it.subject(user).claim("client_id", "unknown") }))
            .andExpect(status().isOk)
        mvc.perform(get(list).with(actor)).andExpect(jsonPath("$.agents[1].provider").value("other"))
    }

    companion object {
        private val user = "agent-test-" + UUID.randomUUID()
        @JvmStatic @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { System.getenv("WORKOUT_INTEGRATION_DB_URL") }
            registry.add("fitai.agents.chatgpt-client-ids") { "chat-client" }
        }
    }
}

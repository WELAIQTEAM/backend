package fitai.backend.adapters.`in`.http.program

import org.junit.jupiter.api.BeforeEach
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import tools.jackson.databind.ObjectMapper
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "WORKOUT_INTEGRATION_DB_URL", matches = "jdbc:postgresql:.*")
class ProgramLifecycleIntegrationTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var json: ObjectMapper
    private val user = "program-test-${UUID.randomUUID()}"
    private val today = LocalDate.now(ZoneOffset.UTC)

    @BeforeEach
    fun createOwner() {
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", user)
    }

    private fun request(builder: MockHttpServletRequestBuilder, payload: String? = null) =
        mvc.perform(builder.with(jwt().jwt { it.subject(user) }).apply {
            if (payload != null) contentType("application/json").content(payload)
        })

    private fun draft(): String {
        val response = request(post("/api/v1/programs"),
            """{"title":"Strength","start_date":"$today","duration_weeks":2,"phases":[{"title":"Build","duration_weeks":2}]}""")
            .andExpect(status().isCreated).andReturn()
        return json.readTree(response.response.contentAsString)["id"].asText()
    }

    private fun schedule(program: String): String {
        val response = request(post("/api/v1/workouts"),
            """{"program_id":"$program","title":"Session","scheduled_date":"$today"}""")
            .andExpect(status().isCreated).andExpect(jsonPath("$.program_id").value(program)).andReturn()
        return json.readTree(response.response.contentAsString)["id"].asText()
    }

    @Test
    fun `replace after a running workout completes retries safely and preserves finished results`() {
        val old = draft()
        val session = schedule(old)
        val remaining = schedule(old)
        request(post("/api/v1/programs/$old/activate")).andExpect(status().isOk)
        request(post("/api/v1/workouts/$session/start")).andExpect(status().isOk)
        val next = draft()
        schedule(next)
        val key = UUID.randomUUID().toString()
        fun replaceWith(id: String) = request(post("/api/v1/programs/$old/replace").header("Idempotency-Key", key),
            """{"replacement_program_id":"$id"}""")
        replaceWith(next).andExpect(status().isConflict)
            .andExpect(jsonPath("$.meta.workoutId").value(session))
        request(post("/api/v1/programs/$old/end-early")).andExpect(status().isConflict)
        request(get("/api/v1/programs/$next")).andExpect(jsonPath("$.status").value("draft"))
        request(post("/api/v1/workouts/$session/finish"), "{}").andExpect(status().isOk)
        repeat(2) { replaceWith(next).andExpect(status().isOk).andExpect(jsonPath("$.new_program_id").value(next)) }
        replaceWith(old).andExpect(status().isConflict).andExpect(jsonPath("$.code").value("program.key.conflict"))
        request(get("/api/v1/programs/$old")).andExpect(jsonPath("$.counts.finished").value(1))
            .andExpect(jsonPath("$.counts.skipped").value(1)).andExpect(jsonPath("$.closure_reason").value("replaced"))
        request(get("/api/v1/workouts").param("program_id", old).param("status", "skipped"))
            .andExpect(jsonPath("$[0].id").value(remaining)).andExpect(jsonPath("$.length()").value(1))
        request(get("/api/v1/programs/$next")).andExpect(jsonPath("$.status").value("active"))
        request(post("/api/v1/programs/$next/end-early")).andExpect(status().isOk)
        request(get("/api/v1/programs/$next")).andExpect(jsonPath("$.closure_reason").value("ended_early"))
    }

    @Test
    fun `draft may be emptied and deleting last pending session closes the active program`() {
        val id = draft()
        val first = schedule(id)
        request(post("/api/v1/workouts/$first/start")).andExpect(status().isConflict)
        request(delete("/api/v1/workouts/$first")).andExpect(status().isNoContent)
        request(post("/api/v1/programs/$id/activate")).andExpect(status().isConflict)
        val session = schedule(id)
        request(post("/api/v1/programs/$id/activate")).andExpect(status().isOk)
        request(delete("/api/v1/workouts/$session")).andExpect(status().isConflict)
        val remaining = schedule(id)
        request(post("/api/v1/workouts/$session/start")).andExpect(status().isOk)
        request(post("/api/v1/workouts/$session/finish"), "{}").andExpect(status().isOk)
        request(get("/api/v1/programs/$id")).andExpect(jsonPath("$.status").value("active"))
        request(delete("/api/v1/workouts/$remaining")).andExpect(status().isNoContent)
        request(get("/api/v1/programs/$id")).andExpect(jsonPath("$.closure_reason").value("all_workouts_terminal"))
    }

    @Test
    fun `finishing the last open workout immediately closes only its program`() {
        val first = draft()
        val second = draft()
        val session = schedule(first)
        schedule(second)
        listOf(first, second).forEach { request(post("/api/v1/programs/$it/activate")).andExpect(status().isOk) }
        request(post("/api/v1/workouts/$session/start")).andExpect(status().isOk)
        request(post("/api/v1/programs/$second/end-early")).andExpect(status().isOk)
        request(post("/api/v1/workouts/$session/finish"), "{}").andExpect(status().isOk)
        request(get("/api/v1/programs/$first")).andExpect(jsonPath("$.closure_reason").value("all_workouts_terminal"))
    }

    @Test
    fun `MCP creates a draft schedules a workout and activates it`() {
        fun call(name: String, arguments: String): tools.jackson.databind.JsonNode {
            val payload = """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$name","arguments":$arguments}}"""
            val response = request(post("/mcp").header("Accept", "application/json, text/event-stream"), payload)
                .andExpect(status().isOk).andReturn().response.contentAsString
            val data = response.lineSequence().firstOrNull { it.startsWith("data:") }?.removePrefix("data:") ?: response
            val reply = json.readTree(data)
            org.junit.jupiter.api.Assertions.assertFalse(reply.has("error"), data)
            val result = reply["result"]
            org.junit.jupiter.api.Assertions.assertFalse(result.path("isError").asBoolean(false), data)
            return json.readTree(result["content"][0]["text"].asText())
        }
        val program = call("create_program", """{"body":{"title":"MCP program","startDate":"$today","durationWeeks":1}}""")
        val id = program["id"].asText()
        call("schedule_workout", """{"programId":"$id","title":"Session","scheduledDate":"$today"}""")
        val activated = call("activate_program", """{"programId":"$id"}""")
        org.junit.jupiter.api.Assertions.assertEquals("active", activated["status"].asText())
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun datasource(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { System.getenv("WORKOUT_INTEGRATION_DB_URL") }
        }
    }
}

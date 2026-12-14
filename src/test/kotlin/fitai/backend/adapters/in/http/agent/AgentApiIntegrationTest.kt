package fitai.backend.adapters.`in`.http.agent

import jakarta.persistence.EntityManager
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
import tools.jackson.databind.ObjectMapper
import java.util.UUID
import kotlin.test.assertEquals

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "WORKOUT_INTEGRATION_DB_URL", matches = "jdbc:postgresql:.*")
@Transactional
class AgentApiIntegrationTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var jdbc: JdbcTemplate

    @Autowired lateinit var entityManager: EntityManager
    @Autowired lateinit var json: ObjectMapper

    private fun toolsList() = post("/mcp").contentType("application/json").accept("application/json", "text/event-stream")
        .content("""{"jsonrpc":"2.0","id":1,"method":"tools/list"}""")

    @Test
    fun `lists clients after authenticated MCP use and isolates users`() {
        val actor = jwt().jwt { it.subject(user).claim("client_id", "chat-client") }
        val list = "/api/v1/me/agents"
        mvc.perform(get(list)).andExpect(status().isUnauthorized)
        mvc.perform(get(list).with(actor)).andExpect(status().isOk)
            .andExpect(content().json("""{"agents":[]}""", org.springframework.test.json.JsonCompareMode.STRICT))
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

    @Test
    fun `reports both Cursor and Grok clients as grok without changing client IDs`() {
        for (id in listOf("cursor-client", "grok-client")) {
            val actor = jwt().jwt { it.subject(user).claim("client_id", id) }
            mvc.perform(toolsList().with(actor)).andExpect(status().isOk)
        }
        mvc.perform(get("/api/v1/me/agents").with(jwt().jwt { it.subject(user) }))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.agents.length()").value(2))
            .andExpect(jsonPath("$.agents[0].client_id").value("cursor-client"))
            .andExpect(jsonPath("$.agents[0].provider").value("grok"))
            .andExpect(jsonPath("$.agents[1].client_id").value("grok-client"))
            .andExpect(jsonPath("$.agents[1].provider").value("grok"))
    }

    @Test
    fun `Cursor completes first program setup through MCP before any workout starts`() {
        val actor = jwt().jwt { it.subject(user).claim("client_id", "cursor-client") }
        fun call(name: String, args: String = "{}", expectedError: Boolean = false): String {
            val payload = """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$name","arguments":$args}}"""
            val response = mvc.perform(post("/mcp").with(actor).contentType("application/json")
                .accept("application/json", "text/event-stream").content(payload))
                .andExpect(status().isOk).andReturn().response.contentAsString
            val data = response.lineSequence().firstOrNull { it.startsWith("data:") }?.removePrefix("data:") ?: response
            val result = json.readTree(data).required("result")
            assertEquals(expectedError, result.path("isError").asBoolean(false), "$name: $data")
            return result["content"][0]["text"].asString()
        }

        val missing = call("get_profile", expectedError = true)
        assertEquals("profile.not_found", json.readTree(missing)["code"].asString())
        assertEquals("[]", call("list_programs"))
        call("save_profile", """{"gender":"female","weightKg":65}""")
        // The test transaction spans requests. Flush the JPA insert before JDBC locks the owner.
        entityManager.flush()
        assertEquals("female", json.readTree(call("get_profile"))["gender"].asString())

        val exercise = UUID.randomUUID()
        jdbc.update("insert into exercise_categories(id,name) values (919115,'Setup tests')")
        jdbc.update("insert into exercises(id,category_id,name,measurement_type) values (?,919115,'Setup pushups','reps')", exercise)
        val found = call("search_exercises", """{"query":"Setup pushups","limit":1}""")
        assertEquals(exercise.toString(), json.readTree(found)[0]["id"].asString())
        val detail = call("get_exercise", """{"exerciseId":"$exercise"}""")
        assertEquals("reps", json.readTree(detail)["measurementType"].asString())

        val program = call("create_program", """{"body":{"title":"First program","durationWeeks":4}}""")
        val id = json.readTree(program)["id"].asString()
        val templates = listOf("A", "B").map { title ->
            val args = """{"programId":"$id","body":{"title":"$title","exercises":[
                {"exerciseId":"$exercise","restSeconds":60,"sets":[{"reps":8},{"reps":8}]}]}}"""
            json.readTree(call("create_workout_template", args))["id"].asString()
        }
        val ids = json.writeValueAsString(templates)
        call("set_program_schedule", """{"programId":"$id","weekdays":[1,3,5],"templateIds":$ids}""")
        val query = """{"programId":"$id"}"""
        val active = json.readTree(call("get_program", query))
        assertEquals("active", active["status"].asString())
        assertEquals("[1,3,5]", active["schedule"]["weekdays"].toString())
        assertEquals(ids, active["schedule"]["templateIds"].toString())
        val preview = json.readTree(call("list_workout_templates", query))["templates"]
        assertEquals(templates.toSet(), (0 until preview.size()).map { preview[it]["id"].asString() }.toSet())
        for (template in preview) {
            val entry = template["exercises"][0]
            assertEquals(exercise.toString(), entry["exerciseId"].asString())
            assertEquals(60, entry["restSeconds"].asInt())
            assertEquals(listOf(8, 8), (0 until entry["sets"].size()).map { entry["sets"][it]["reps"].asInt() })
        }
        mvc.perform(get("/api/v1/me/agents").with(actor))
            .andExpect(jsonPath("$.agents.length()").value(1))
            .andExpect(jsonPath("$.agents[0].provider").value("grok"))
    }

    @Test
    fun `authenticated authorship filtered cards and retryable change history are account scoped`() {
        val other = UUID.randomUUID().toString()
        for (owner in listOf(user, other))
            jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", owner)
        fun actor(owner: String, client: String) = jwt().jwt { it.subject(owner).claim("client_id", client) }
        fun call(name: String, args: String, client: String = "chat-client", owner: String = user): tools.jackson.databind.JsonNode {
            val payload = """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$name","arguments":$args}}"""
            val response = mvc.perform(post("/mcp").with(actor(owner, client)).contentType("application/json")
                .accept("application/json", "text/event-stream").content(payload))
                .andExpect(status().isOk).andReturn().response.contentAsString
            val data = response.lineSequence().firstOrNull { it.startsWith("data:") }?.removePrefix("data:") ?: response
            return json.readTree(json.readTree(data).required("result")["content"][0]["text"].asString())
        }

        val prompt = "p".repeat(200) + "private"
        val args = """{"body":{"title":"Plan","durationWeeks":2},"originalPrompt":"$prompt"}"""
        val id = call("create_program", args, "cursor-client")["id"].asString()
        call("create_program", args, "cursor-client", other)
        call("create_program", args)
        val path = "/api/v1/programs"
        val owner = actor(user, "chat-client")
        mvc.perform(get(path).with(owner)).andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].original_prompt_preview").doesNotExist())
        mvc.perform(get(path).with(owner).param("created_by", "grok").param("status", "draft", "active"))
            .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(id))
            .andExpect(jsonPath("$[0].created_by").value("grok")).andExpect(jsonPath("$[0].created_at").isString)
            .andExpect(jsonPath("$[0].original_prompt_preview").value(prompt.take(200)))
            .andExpect(jsonPath("$[0].original_prompt").doesNotExist()).andExpect(jsonPath("$[0].changes").doesNotExist())
        mvc.perform(get(path).with(owner).param("created_by", "grok").param("status", "active"))
            .andExpect(jsonPath("$.length()").value(0))
        mvc.perform(get(path).with(owner).param("status", "draft", "closed"))
            .andExpect(status().isUnprocessableContent).andExpect(jsonPath("$.code").value("program.status.invalid"))
        mvc.perform(get("$path/$id").with(owner)).andExpect(jsonPath("$.changes").isEmpty)
        val template = call("create_workout_template", """{"programId":"$id","body":{"title":"A"}}""")["id"].asString()
        call("set_program_schedule", """{"programId":"$id","weekdays":[1],"templateIds":["$template"]}""")
        val change = """{"programId":"$id","idempotencyKey":"k1","prompt":"Add A","summary":"Scheduled A"}"""
        val tool = "record_program_change"
        val first = call(tool, change)
        assertEquals("chatgpt", first["provider"].asString())
        assertEquals(first, call(tool, change))
        assertEquals("program.key.conflict", call(tool, change.replace("Add A", "Add B"))["code"].asString())
        assertEquals("program.not_found", call(tool, change, owner = other)["code"].asString())
        mvc.perform(get("$path/$id").with(actor(other, "chat-client"))).andExpect(status().isNotFound)
        mvc.perform(get("$path/$id").with(owner)).andExpect(jsonPath("$.created_by").value("grok"))
            .andExpect(jsonPath("$.original_prompt").value(prompt)).andExpect(jsonPath("$.changes.length()").value(1))
            .andExpect(jsonPath("$.changes[0].provider").value("chatgpt"))
            .andExpect(jsonPath("$.changes[0].created_at").isString)
            .andExpect(jsonPath("$.changes[0].prompt").value("Add A"))
            .andExpect(jsonPath("$.changes[0].summary").value("Scheduled A"))
    }

    @Test
    fun `program OpenAPI exposes author filters and snake case history`() {
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.paths['/api/v1/programs'].get.parameters[*].name",
                org.hamcrest.Matchers.hasItems("created_by", "status")))
            .andExpect(jsonPath("$.components.schemas.ProgramResponse.properties.created_by").exists())
            .andExpect(jsonPath("$.components.schemas.ProgramResponse.properties.created_at").exists())
            .andExpect(jsonPath("$.components.schemas.ProgramResponse.properties.original_prompt_preview").exists())
            .andExpect(jsonPath("$.components.schemas.ProgramResponse.properties.original_prompt").exists())
            .andExpect(jsonPath("$.components.schemas.ProgramResponse.properties.changes").exists())
            .andExpect(jsonPath("$.components.schemas.ProgramChange.properties.created_at").exists())
    }

    companion object {
        private val user = "agent-test-" + UUID.randomUUID()
        @JvmStatic @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { System.getenv("WORKOUT_INTEGRATION_DB_URL") }
            registry.add("fitai.agents.cursor-client-ids") { "cursor-client" }
            registry.add("fitai.agents.grok-client-ids") { "grok-client" }
            registry.add("fitai.agents.chatgpt-client-ids") { "chat-client" }
        }
    }
}

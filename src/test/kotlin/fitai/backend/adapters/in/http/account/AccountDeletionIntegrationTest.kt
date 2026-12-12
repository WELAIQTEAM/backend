package fitai.backend.adapters.`in`.http.account

import com.sun.net.httpserver.HttpServer
import fitai.backend.adapters.out.postgres.account.AccountDeletionRetryJob
import fitai.backend.adapters.out.postgres.outbox.OutboxProcessor
import org.junit.jupiter.api.AfterAll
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.net.InetSocketAddress
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals

@SpringBootTest(properties = ["fitai.outbox.delay-ms=3600000", "fitai.account-deletion.retry-ms=3600000"])
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "WORKOUT_INTEGRATION_DB_URL", matches = "jdbc:postgresql:.*")
class AccountDeletionIntegrationTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var processor: OutboxProcessor
    @Autowired lateinit var retryJob: AccountDeletionRetryJob

    @Test
    fun `successful Logto deletion queues one event even without an onboarding profile`() {
        val userId = "new-account-${UUID.randomUUID()}"
        val calls = AtomicInteger()
        server.createContext("/api/users/$userId") { exchange ->
            exchange.use {
                calls.incrementAndGet()
                it.sendResponseHeaders(204, -1)
            }
        }
        val actor = jwt().jwt { it.subject(userId) }
        repeat(2) {
            mvc.perform(delete("/api/v1/me").with(actor)).andExpect(status().isAccepted)
        }
        assertEquals(1, calls.get())
        assertEquals(1, jdbc.queryForObject(
            "select count(*) from outbox_messages where event_type = 'account.deleted' and payload ->> 'user_id' = ?",
            Int::class.java, userId,
        ))
    }

    @Test
    fun `lost Logto acknowledgement is recovered and only the requesting user's data is erased`() {
        val userId = "delete-${UUID.randomUUID()}"
        val otherUser = "keep-${UUID.randomUUID()}"
        val deletes = AtomicInteger()
        server.createContext("/api/users/$userId") { exchange ->
            exchange.use {
                val authenticated = it.requestMethod == "DELETE" && it.requestHeaders.getFirst("Authorization") == "Bearer mock-token"
                val status = if (!authenticated) 403 else if (deletes.incrementAndGet() == 1) 503 else 404
                if (status == 404) {
                    val body = """{"code":"entity.not_found"}""".toByteArray()
                    it.responseHeaders.add("Content-Type", "application/json")
                    it.sendResponseHeaders(status, body.size.toLong())
                    it.responseBody.write(body)
                } else {
                    it.sendResponseHeaders(status, -1)
                }
            }
        }
        for (id in listOf(userId, otherUser)) {
            jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", id)
            val programId = UUID.randomUUID()
            jdbc.update("insert into training_programs(id, user_id, title, start_date, duration_weeks) values (?, ?, 'Plan', current_date, 1)", programId, id)
            jdbc.update("insert into training_program_phases values (?, 0, 'Phase', 1)", programId)
            jdbc.update("insert into workout_templates(id, program_id, title, exercises) values (?, ?, 'Workout', '[]')", programId, programId)
            jdbc.update("insert into workouts(id, user_id, program_id, template_id, title, started_at) values (?, ?, ?, ?, 'Workout', now())", UUID.randomUUID(), id, programId, programId)
            jdbc.update("insert into agent_activity values (?, 'client', now(), now())", id)
        }
        val request = delete("/api/v1/me")
        mvc.perform(request).andExpect(status().isUnauthorized)
        mvc.perform(delete("/api/v1/me").with(jwt().jwt { it.subject(userId) }))
            .andExpect(status().isServiceUnavailable)
            .andExpect(jsonPath("$.code").value("account.deletion_pending"))

        val eventSql = "from outbox_messages where event_type = 'account.deleted' and payload ->> 'user_id' = ?"
        assertEquals(0, jdbc.queryForObject("select count(*) $eventSql", Int::class.java, userId))
        jdbc.update("update account_deletions set retry_at = now() where user_id = ?", userId)
        retryJob.retry()
        mvc.perform(delete("/api/v1/me").with(jwt().jwt { it.subject(userId) })).andExpect(status().isAccepted)
        assertEquals(2, deletes.get())
        val eventId = jdbc.queryForObject("select id $eventSql", UUID::class.java, userId)!!
        processor.process(eventId)
        assertEquals(0, jdbc.queryForObject("select count(*) from users where id = ?", Int::class.java, userId))
        assertEquals(1, jdbc.queryForObject("select count(*) from users where id = ?", Int::class.java, otherUser))
        for (table in listOf("workouts", "training_programs", "agent_activity")) {
            assertEquals(0, jdbc.queryForObject("select count(*) from $table where user_id = ?", Int::class.java, userId))
            assertEquals(1, jdbc.queryForObject("select count(*) from $table where user_id = ?", Int::class.java, otherUser))
        }
    }

    companion object {
        private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/oidc/token") { exchange ->
                exchange.use {
                    val body = """{"access_token":"mock-token"}""".toByteArray()
                    it.responseHeaders.add("Content-Type", "application/json")
                    it.sendResponseHeaders(200, body.size.toLong())
                    it.responseBody.write(body)
                }
            }
            start()
        }

        @JvmStatic @AfterAll fun stopServer() = server.stop(0)

        @JvmStatic @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { System.getenv("WORKOUT_INTEGRATION_DB_URL") }
            registry.add("LOGTO_MANAGEMENT_ENDPOINT") { "http://127.0.0.1:${server.address.port}" }
            registry.add("LOGTO_MANAGEMENT_CLIENT_ID") { "mock-client" }
            registry.add("LOGTO_MANAGEMENT_CLIENT_SECRET") { "mock-secret" }
        }
    }
}

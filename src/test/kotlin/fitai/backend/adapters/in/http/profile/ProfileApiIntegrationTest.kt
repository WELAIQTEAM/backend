package fitai.backend.adapters.`in`.http.profile

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "WORKOUT_INTEGRATION_DB_URL", matches = "jdbc:postgresql:.*")
@Transactional
class ProfileApiIntegrationTest {
    @Autowired lateinit var mvc: MockMvc

    @Test
    fun `interface annotations map GET and PUT profile requests`() {
        val userId = "profile-api-${UUID.randomUUID()}"
        val actor = jwt().jwt { it.subject(userId) }

        mvc.perform(get("/api/v1/me").with(actor))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.detail").value("Profile not found"))

        mvc.perform(put("/api/v1/me").with(actor)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"gender":"female","weight_kg":65}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(userId))

        mvc.perform(get("/api/v1/me").with(actor))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(userId))
            .andExpect(jsonPath("$.weight_kg").value(65))
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun datasource(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { System.getenv("WORKOUT_INTEGRATION_DB_URL") }
        }
    }
}

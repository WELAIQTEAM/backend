package fitai.backend.adapters.out.postgres.catalog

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
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.http.MediaType
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "WORKOUT_INTEGRATION_DB_URL", matches = "jdbc:postgresql:.*")
@Transactional
class CatalogQueryIntegrationTest {
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var mvc: MockMvc

    @Test
    fun `catalog interface maps import and queries to one controller`() {
        val categoryId = 928_010
        val sourceId = 928_011
        mvc.perform(post("/api/v1/admin/catalog/import")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"categories":[{"id":$categoryId,"name":"Unified Catalog"}],"exercises":[{"source_id":$sourceId,"category_id":$categoryId,"name":"Unified Exercise","equipment":"Bands","measurement_type":"reps"}]}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.created").value(1))
        org.junit.jupiter.api.Assertions.assertEquals("Bands",
            jdbc.queryForObject("select equipment from exercises where source_id = ?", String::class.java, sourceId))
        mvc.perform(get("/api/v1/exercises").with(jwt()).param("category_id", "$categoryId"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].name").value("Unified Exercise"))
    }

    @Test
    fun `five catalog endpoints preserve filters shapes ordering and missing resources`() {
        val categoryId = 928_001
        val muscleId = 928_002
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        jdbc.update("INSERT INTO exercise_categories(id, name) VALUES (?, 'Catalog Test Category')", categoryId)
        jdbc.update("INSERT INTO muscles(id, name) VALUES (?, 'Catalog Test Muscle')", muscleId)
        jdbc.update(
            "INSERT INTO exercises(id, source_id, category_id, name, measurement_type, img_url, description) VALUES (?, 928001, ?, 'Catalog Alpha', 'reps_weight', 'https://example.test/a.png', 'A')",
            first, categoryId,
        )
        jdbc.update(
            "INSERT INTO exercises(id, source_id, category_id, name, measurement_type) VALUES (?, 928002, ?, 'Catalog Beta', 'duration')",
            second, categoryId,
        )
        jdbc.update(
            "INSERT INTO exercise_muscles(exercise_id, muscle_id, profile_kind, display_percentage) VALUES (?, ?, 'overview', 75.50)",
            first, muscleId,
        )
        jdbc.update(
            "INSERT INTO exercise_alternatives(exercise_id, alternative_exercise_id, position) VALUES (?, ?, 0)",
            first, second,
        )

        jdbc.update("update exercises set equipment = 'Barbell' where id = ?", first)
        jdbc.update("insert into exercise_alternatives(exercise_id, alternative_exercise_id, position) values (?, ?, 0)",
            second, first)
        mvc.perform(get("/api/v1/exercises/{id}/alternatives", second).with(jwt()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].category_id").value(categoryId))
            .andExpect(jsonPath("$[0].category_name").value("Catalog Test Category"))
            .andExpect(jsonPath("$[0].img_url").value("https://example.test/a.png"))
            .andExpect(jsonPath("$[0].primary_muscle").value("Catalog Test Muscle"))
            .andExpect(jsonPath("$[0].equipment").value("Barbell"))
        jdbc.update("delete from exercise_alternatives where exercise_id = ?", second)

        mvc.perform(get("/api/v1/exercise-categories").with(jwt()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[?(@.id == 928001)].name").exists())
        mvc.perform(get("/api/v1/muscles").with(jwt()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[?(@.id == 928002)].name").exists())
        mvc.perform(get("/api/v1/exercises").with(jwt())
            .param("q", "catalog").param("category_id", "$categoryId").param("muscle_id", "$muscleId")
            .param("measurement_type", "reps_weight"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].id").value(first.toString()))
            .andExpect(jsonPath("$[0].img_url").value("https://example.test/a.png"))
            .andExpect(jsonPath("$[1]").doesNotExist())
        mvc.perform(get("/api/v1/exercises/{id}", first).with(jwt()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.source_id").value(928001))
            .andExpect(jsonPath("$.muscles[0].display_percentage").value(75.5))
        mvc.perform(get("/api/v1/exercises/{id}/alternatives", first).with(jwt()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].id").value(second.toString()))
            .andExpect(jsonPath("$[0].position").value(0))
        mvc.perform(get("/api/v1/exercises/{id}/alternatives", second).with(jwt()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isEmpty())
        mvc.perform(get("/api/v1/exercises/{id}", UUID.randomUUID()).with(jwt()))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.detail").value("Resource not found"))
        mvc.perform(get("/api/v1/exercises/{id}/alternatives", UUID.randomUUID()).with(jwt()))
            .andExpect(status().isNotFound)
        mvc.perform(get("/api/v1/exercises").with(jwt()).param("limit", "101"))
            .andExpect(status().isUnprocessableContent)
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun datasource(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { System.getenv("WORKOUT_INTEGRATION_DB_URL") }
        }
    }
}

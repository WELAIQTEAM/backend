package fitai.backend.config

import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.adapters.`in`.http.profile.ProfileController
import fitai.backend.adapters.`in`.profile.UserProfileResponse
import fitai.backend.adapters.`in`.http.workout.WorkoutResponse
import fitai.backend.adapters.`in`.http.workout.WorkoutSummaryResponse
import fitai.backend.adapters.`in`.http.workout.PlannedExerciseResponse
import fitai.backend.adapters.`in`.http.workout.PlannedSetResponse
import tools.jackson.databind.ObjectMapper
import org.springframework.ai.util.JsonHelper
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import fitai.backend.core.application.commands.profile.SaveProfileCommandHandler
import fitai.backend.core.application.queries.profile.GetProfileQueryHandler
import org.junit.jupiter.api.Test
import org.springdoc.core.configuration.SpringDocConfiguration
import org.springdoc.core.properties.SpringDocConfigProperties
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.ImportAutoConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.hamcrest.Matchers.hasItem
import org.hamcrest.Matchers.not

@WebMvcTest(ProfileController::class)
@AutoConfigureMockMvc(addFilters = false)
@Import(OpenApiConfig::class)
@ImportAutoConfiguration(SpringDocConfiguration::class, SpringDocConfigProperties::class, SpringDocWebMvcConfiguration::class)
class OpenApiNamingTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var mapper: ObjectMapper
    @MockitoBean lateinit var getProfile: GetProfileQueryHandler
    @MockitoBean lateinit var saveProfile: SaveProfileCommandHandler

    @Test
    fun `profile schemas use snake case`() {
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.components.schemas.ErrorResponse.required", hasItem("code")))
            .andExpect(jsonPath("$.components.schemas.ErrorResponse.required", hasItem("detail")))
            .andExpect(jsonPath("$.components.schemas.ErrorResponse.required", hasItem("meta")))
            .andExpect(jsonPath("$.components.schemas.ErrorResponse.properties.meta").exists())
            .andExpect(jsonPath("$.components.schemas.SaveProfileRequest.properties.weight_kg").exists())
            .andExpect(jsonPath("$.components.schemas.SaveProfileRequest.properties.max_push_ups").exists())
            .andExpect(jsonPath("$.components.schemas.UserProfileResponse.properties.bench_press_kg").exists())
            .andExpect(jsonPath("$.components.schemas.UserProfileResponse.properties.squat_kg").exists())
            .andExpect(jsonPath("$.components.schemas.UserProfileResponse.properties.weightKg").doesNotExist())
            .andExpect(jsonPath("$.components.schemas.SaveProfileRequest.required", hasItem("gender")))
            .andExpect(jsonPath("$.components.schemas.SaveProfileRequest.required", not(hasItem("max_push_ups"))))
            .andExpect(jsonPath("$.components.schemas.UserProfileResponse.required", hasItem("gender")))
            .andExpect(jsonPath("$.components.schemas.UserProfileResponse.required", not(hasItem("max_push_ups"))))
            .andExpect(jsonPath("$.components.schemas.SaveProfileRequest.properties.max_push_ups.type", hasItem("null")))
    }
    @Test
    fun `error response always includes metadata and preserves its keys`() {
        val empty = mapper.readTree(mapper.writeValueAsString(ErrorResponse("profile.not_found", "Profile not found")))
        assertTrue(empty.has("meta"))
        assertTrue(empty["meta"].isObject)
        assertEquals(0, empty["meta"].size())
        val conflict = mapper.readTree(mapper.writeValueAsString(ErrorResponse("workout.already_in_progress", "Conflict", mapOf("workoutId" to "123"))))
        assertEquals("123", conflict["meta"]["workoutId"].asText())
        assertFalse(conflict.has("workoutId"))
    }

    @Test
    fun `workout list response contains exercises without plan or executions`() {
        val response = WorkoutSummaryResponse(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "Training", 0, null, null, "in_progress", emptyList())
        for (json in listOf(mapper.readTree(mapper.writeValueAsString(response)), mapper.readTree(JsonHelper().toJson(response)))) {
            assertTrue(json.has("exercises"))
            assertFalse(json.has("plan"))
            assertFalse(json.has("executions"))
        }
    }

    @Test
    fun `response JSON omits null properties including nested values`() {
        val profile = mapper.readTree(mapper.writeValueAsString(UserProfileResponse("user", "male", 80, null, 0, null)))
        assertFalse(profile.has("max_push_ups"))
        assertTrue(profile.has("bench_press_kg"))

        val id = UUID.randomUUID()
        val workout = WorkoutResponse(
            id, UUID.randomUUID(), id, "Training", 0, null, null, "in_progress",
            listOf(PlannedExerciseResponse(id, id, 0, null, listOf(PlannedSetResponse(id, 0, "working", null, null, null, 10)))),
            emptyList(),
            emptyList(),
        )
        val json = mapper.readTree(mapper.writeValueAsString(workout))
        assertFalse(json.has("scheduled_date"))
        assertTrue(json.has("started_at_ms"))
        assertTrue(json.has("template_id"))
        assertFalse(json.has("skipped_at"))
        assertTrue(json.has("executions"))
        val set = json["plan"][0]["sets"][0]
        assertFalse(set.has("target_weight_kg"))
        assertEquals(10, set["reps"].asInt())
        assertFalse(set.has("min_reps"))
        assertFalse(set.has("max_reps"))

        // MCP tool callbacks use JsonHelper's own mapper rather than Spring's HTTP mapper.
        val mcpJson = mapper.readTree(JsonHelper().toJson(workout))
        assertFalse(mcpJson.has("scheduledDate"))
        assertFalse(mcpJson["plan"][0]["sets"][0].has("targetWeightKg"))
        assertTrue(mcpJson["plan"][0]["sets"][0].has("reps"))
    }

}

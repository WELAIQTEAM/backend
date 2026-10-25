package fitai.backend.adapters.`in`.http.profile

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tools.jackson.databind.PropertyNamingStrategies
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule

class ProfileJsonTest {
    private val mapper = JsonMapper.builder()
        .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
        .addModule(KotlinModule.Builder().build())
        .build()

    @Test
    fun `response uses snake case in JSON`() {
        val json = mapper.writeValueAsString(
            ProfileResponse(UserProfileResponse("logto-1", "female", 65, 18, 45, 70)),
        )

        assertTrue(json.contains("\"profile\":{"))
        assertTrue(json.contains("\"id\":\"logto-1\""))
        assertFalse(json.contains("\"user_id\""))
        assertTrue(json.contains("\"weight_kg\":65"))
        assertTrue(json.contains("\"max_push_ups\":18"))
        assertTrue(json.contains("\"bench_press_kg\":45"))
        assertTrue(json.contains("\"squat_kg\":70"))
        assertFalse(json.contains("weightKg"))
        assertFalse(json.contains("maxPushUps"))
    }

    @Test
    fun `request accepts snake case and omitted unknown strengths`() {
        val request = mapper.readValue(
            """{"gender":"male","weight_kg":78,"max_push_ups":20}""",
            SaveProfileRequest::class.java,
        )

        assertEquals("male", request.gender)
        assertEquals(78, request.weightKg)
        assertEquals(20, request.maxPushUps)
        assertNull(request.benchPressKg)
        assertNull(request.squatKg)
    }
}

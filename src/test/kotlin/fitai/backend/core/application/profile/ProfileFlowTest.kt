package fitai.backend.core.application.profile

import fitai.backend.adapters.`in`.http.profile.ProfileController
import fitai.backend.adapters.`in`.http.profile.ProfileErrorResponse
import fitai.backend.adapters.`in`.http.profile.ProfileResponse
import fitai.backend.adapters.`in`.http.profile.SaveProfileRequest
import fitai.backend.adapters.`in`.http.profile.SaveProfileResponse
import fitai.backend.adapters.`in`.http.profile.UserProfileResponse
import fitai.backend.core.application.commands.profile.SaveProfileHandler
import fitai.backend.core.application.queries.profile.GetProfileQuery
import fitai.backend.core.domain.model.profile.UserProfile
import fitai.backend.core.ports.profile.ProfileRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.springframework.security.oauth2.jwt.Jwt

class ProfileFlowTest {
    private class MemoryProfiles : ProfileRepository {
        val entries = mutableMapOf<String, UserProfile>()

        override fun findById(userId: String): UserProfile? = entries[userId]

        override fun save(profile: UserProfile) {
            entries[profile.id] = profile
        }
    }

    private fun controller(profiles: MemoryProfiles) =
        ProfileController(GetProfileQuery(profiles), SaveProfileHandler(profiles))

    private fun profile(controller: ProfileController, jwt: Jwt): UserProfileResponse {
        val response = controller.get(jwt)
        assertEquals(200, response.statusCode.value())
        val body = response.body as ProfileResponse
        assertEquals(jwt.subject, body.profile.id)
        return body.profile
    }

    private fun token(subject: String): Jwt = Jwt.withTokenValue("test")
        .header("alg", "RS256")
        .claim("sub", subject)
        .build()

    @Test
    fun `missing profile means onboarding is not complete`() {
        val response = controller(MemoryProfiles()).get(token("logto-1"))

        assertEquals(404, response.statusCode.value())
        assertEquals(ProfileErrorResponse("Profile not found"), response.body)
    }

    @Test
    fun `saving onboarding creates a profile for the token subject`() {
        val profiles = MemoryProfiles()
        val controller = controller(profiles)
        val jwt = token("logto-1")

        val saved = controller.put(jwt, SaveProfileRequest("female", 65, 18, 45, 70))

        assertEquals(200, saved.statusCode.value())
        assertEquals(SaveProfileResponse("logto-1"), saved.body)
        val profile = profile(controller, jwt)
        assertEquals("logto-1", profile.id)
        assertEquals("female", profile.gender)
        assertEquals(65, profile.weightKg)
        assertEquals(18, profile.maxPushUps)
        assertEquals(45, profile.benchPressKg)
        assertEquals(70, profile.squatKg)
    }

    @Test
    fun `unknown strength values are allowed and later updates can clear them`() {
        val profiles = MemoryProfiles()
        val controller = controller(profiles)
        val jwt = token("logto-1")
        controller.put(jwt, SaveProfileRequest("male", 78, 20, 60, 80))

        controller.put(jwt, SaveProfileRequest("male", 80))

        val profile = profile(controller, jwt)
        assertEquals(80, profile.weightKg)
        assertNull(profile.maxPushUps)
        assertNull(profile.benchPressKg)
        assertNull(profile.squatKg)
        assertEquals(1, profiles.entries.size)
    }

    @Test
    fun `invalid onboarding data does not create a completed profile`() {
        val profiles = MemoryProfiles()
        val controller = controller(profiles)
        val jwt = token("logto-1")

        val invalidGender = controller.put(jwt, SaveProfileRequest("other", 78))
        val invalidWeight = controller.put(jwt, SaveProfileRequest("male", 19))
        val invalidStrength = controller.put(jwt, SaveProfileRequest("male", 78, -1))

        assertEquals(422, invalidGender.statusCode.value())
        assertEquals(422, invalidWeight.statusCode.value())
        assertEquals(422, invalidStrength.statusCode.value())
        assertEquals(ProfileErrorResponse("Gender must be male or female"), invalidGender.body)
        assertEquals(404, controller.get(jwt).statusCode.value())
        assertEquals(0, profiles.entries.size)
    }

    @Test
    fun `invalid update keeps the previous completed profile`() {
        val profiles = MemoryProfiles()
        val controller = controller(profiles)
        val jwt = token("logto-1")
        controller.put(jwt, SaveProfileRequest("male", 78, 20, 60, 80))

        val rejected = controller.put(jwt, SaveProfileRequest("female", 80, 1001))

        assertEquals(422, rejected.statusCode.value())
        assertEquals("male", profile(controller, jwt).gender)
        assertEquals(20, profile(controller, jwt).maxPushUps)
    }

    @Test
    fun `profiles stay isolated by Logto subject`() {
        val profiles = MemoryProfiles()
        val controller = controller(profiles)
        controller.put(token("logto-1"), SaveProfileRequest("male", 78))
        controller.put(token("logto-2"), SaveProfileRequest("female", 65))

        assertEquals("male", profile(controller, token("logto-1")).gender)
        assertEquals("female", profile(controller, token("logto-2")).gender)
    }
}

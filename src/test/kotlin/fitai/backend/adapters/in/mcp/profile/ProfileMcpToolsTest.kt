package fitai.backend.adapters.`in`.mcp.profile

import fitai.backend.core.application.commands.profile.SaveProfileHandler
import fitai.backend.core.application.queries.profile.GetProfileQuery
import fitai.backend.core.domain.model.profile.UserProfile
import fitai.backend.core.ports.profile.ProfileRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken

class ProfileMcpToolsTest {
    private class MemoryProfiles : ProfileRepository {
        val entries = mutableMapOf<String, UserProfile>()
        override fun findById(userId: String): UserProfile? = entries[userId]
        override fun save(profile: UserProfile) { entries[profile.id] = profile }
    }

    private fun tools(profiles: MemoryProfiles) = ProfileMcpTools(
        GetProfileQuery(profiles), SaveProfileHandler(profiles),
    )

    private fun asUser(userId: String, action: () -> Unit) {
        val jwt = Jwt.withTokenValue("test").header("alg", "RS256").claim("sub", userId).build()
        SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(jwt)
        try { action() } finally { SecurityContextHolder.clearContext() }
    }

    @Test
    fun `tools use the authenticated subject and snake case profile fields`() {
        val profiles = MemoryProfiles()
        val tools = tools(profiles)
        asUser("logto-1") {
            assertEquals(mapOf("id" to "logto-1"), tools.saveProfile("female", 65, 18, 45, 70))
            val result = tools.getProfile()
            assertEquals(false, result.containsKey("user_id"))
            val profile = result["profile"] as Map<*, *>
            assertEquals("logto-1", profile["id"])
            assertEquals(65, profile["weight_kg"])
            assertEquals(18, profile["max_push_ups"])
        }
        asUser("logto-2") {
            assertThrows(IllegalStateException::class.java) { tools.getProfile() }
        }
        assertEquals(1, profiles.entries.size)
    }

    @Test
    fun `tools reject missing authentication and invalid profile`() {
        val tools = tools(MemoryProfiles())
        assertThrows(IllegalStateException::class.java) { tools.getProfile() }
        asUser("logto-1") {
            assertThrows(IllegalArgumentException::class.java) {
                tools.saveProfile("other", 65, null, null, null)
            }
        }
    }
}

package fitai.backend.adapters.`in`.mcp.profile

import fitai.backend.adapters.`in`.profile.SaveProfileResponse
import fitai.backend.adapters.`in`.profile.UserProfileResponse
import fitai.backend.core.application.commands.profile.SaveProfileCommandHandler
import fitai.backend.core.application.queries.profile.GetProfileQueryHandler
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

    private fun asUser(userId: String, action: () -> Unit) {
        val jwt = Jwt.withTokenValue("test").header("alg", "RS256").claim("sub", userId).build()
        SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(jwt)
        try { action() } finally { SecurityContextHolder.clearContext() }
    }

    @Test
    fun `tools use the authenticated subject and snake case profile fields`() {
        val profiles = MemoryProfiles()
        val get = GetProfileMcpTool(GetProfileQueryHandler(profiles))
        val save = SaveProfileMcpTool(SaveProfileCommandHandler(profiles))
        asUser("logto-1") {
            assertEquals(SaveProfileResponse("logto-1"), save.saveProfile("female", 65, 18, 45, 70))
            val result = get.getProfile()
            assertEquals(UserProfileResponse("logto-1", "female", 65, 18, 45, 70), result)
        }
        asUser("logto-2") {
            assertThrows(IllegalStateException::class.java) { get.getProfile() }
        }
        assertEquals(1, profiles.entries.size)
    }

    @Test
    fun `tools reject missing authentication and invalid profile`() {
        val profiles = MemoryProfiles()
        val get = GetProfileMcpTool(GetProfileQueryHandler(profiles))
        val save = SaveProfileMcpTool(SaveProfileCommandHandler(profiles))
        assertThrows(IllegalStateException::class.java) { get.getProfile() }
        asUser("logto-1") {
            assertThrows(IllegalArgumentException::class.java) {
                save.saveProfile("other", 65, null, null, null)
            }
        }
    }
}

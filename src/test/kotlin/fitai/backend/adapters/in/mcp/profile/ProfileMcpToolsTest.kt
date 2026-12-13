package fitai.backend.adapters.`in`.mcp.profile

import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import io.modelcontextprotocol.spec.McpSchema.TextContent
import tools.jackson.databind.json.JsonMapper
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
    private fun CallToolResult.payload(expectedError: Boolean = false): tools.jackson.databind.JsonNode {
        assertEquals(expectedError, isError())
        return JsonMapper.builder().build().readTree((content().single() as TextContent).text())
    }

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
    fun `tools use the authenticated subject and camel case profile fields`() {
        val profiles = MemoryProfiles()
        val get = GetProfileMcpTool(GetProfileQueryHandler(profiles))
        val save = SaveProfileMcpTool(SaveProfileCommandHandler(profiles))
        asUser("logto-1") {
            assertEquals("logto-1", save.saveProfile("female", 65, 18, 45, 70).payload()["id"].asString())
            val result = get.getProfile().payload()
            assertEquals("logto-1", result["id"].asString())
            assertEquals("female", result["gender"].asString())
            assertEquals(65, result["weightKg"].asInt())
            assertEquals(18, result["maxPushUps"].asInt())
            assertEquals(45, result["benchPressKg"].asInt())
            assertEquals(70, result["squatKg"].asInt())
        }
        asUser("logto-2") {
            assertEquals("profile.not_found", get.getProfile().payload(true)["code"].asString())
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
            val error = save.saveProfile("other", 65, null, null, null).payload(true)
            assertEquals("profile.gender.invalid", error["code"].asString())
        }
    }
}

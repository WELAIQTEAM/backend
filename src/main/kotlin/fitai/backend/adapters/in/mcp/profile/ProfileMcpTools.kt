package fitai.backend.adapters.`in`.mcp.profile

import fitai.backend.core.application.commands.profile.SaveProfileCommand
import fitai.backend.core.application.commands.profile.SaveProfileHandler
import fitai.backend.core.application.queries.profile.GetProfileQuery
import fitai.backend.shared.domain.DomainResult
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component

@Component
class ProfileMcpTools(
    private val getProfile: GetProfileQuery,
    private val saveProfile: SaveProfileHandler,
) {
    @McpTool(name = "get_profile", description = "Get the authenticated user's onboarding profile. If it is missing, ask the user for their onboarding values.")
    fun getProfile(): Map<String, Any> {
        val userId = currentUserId()
        val profile = getProfile.handle(userId).profile ?: error("Profile not found")
        return mapOf(
            "profile" to mapOf(
                "id" to profile.id,
                "gender" to profile.gender,
                "weight_kg" to profile.weightKg,
                "max_push_ups" to profile.maxPushUps,
                "bench_press_kg" to profile.benchPressKg,
                "squat_kg" to profile.squatKg,
            ),
        )
    }

    @McpTool(name = "save_profile", description = "Create or update the authenticated user's onboarding profile. Ask for gender, weight and strength values; never invent them.")
    fun saveProfile(
        @McpToolParam(description = "male or female") gender: String,
        @McpToolParam(description = "Body weight in kilograms, from 20 to 400") weightKg: Int,
        @McpToolParam(description = "Maximum push-ups, from 0 to 1000; omit if unknown", required = false) maxPushUps: Int?,
        @McpToolParam(description = "Bench press in kilograms, from 0 to 1000; omit if unknown", required = false) benchPressKg: Int?,
        @McpToolParam(description = "Barbell squat in kilograms, from 0 to 1000; omit if unknown", required = false) squatKg: Int?,
    ): Map<String, String> {
        val result = saveProfile.handle(SaveProfileCommand(
            currentUserId(), gender, weightKg, maxPushUps, benchPressKg, squatKg,
        ))
        return when (result) {
            is DomainResult.Success -> mapOf("id" to result.value)
            is DomainResult.Failure -> throw IllegalArgumentException(result.error.message)
        }
    }

    private fun currentUserId(): String {
        val authentication = SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken
            ?: error("Authenticated user required")
        return authentication.token.subject?.takeIf { it.isNotBlank() }
            ?: error("Authenticated user required")
    }
}

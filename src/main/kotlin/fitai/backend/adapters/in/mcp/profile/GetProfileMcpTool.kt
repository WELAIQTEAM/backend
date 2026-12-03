package fitai.backend.adapters.`in`.mcp.profile

import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.profile.UserProfileResponse
import fitai.backend.core.application.queries.profile.GetProfileQuery
import fitai.backend.core.application.queries.profile.GetProfileQueryHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.stereotype.Component

@Component
class GetProfileMcpTool(
    private val getProfile: GetProfileQueryHandler,
) {
    @McpTool(
        name = "get_profile",
        description = "Get the authenticated user's onboarding profile. If it is missing, ask the user for their onboarding values."
    )
    fun getProfile(): UserProfileResponse {
        val userId = currentMcpUserId()
        val profile = getProfile.handle(GetProfileQuery(userId)).fold(
            onSuccess = { it },
            onFailure = { error(it.message) },
        )
        return UserProfileResponse(
            profile.id,
            profile.gender,
            profile.weightKg,
            profile.maxPushUps,
            profile.benchPressKg,
            profile.squatKg,
        )
    }
}

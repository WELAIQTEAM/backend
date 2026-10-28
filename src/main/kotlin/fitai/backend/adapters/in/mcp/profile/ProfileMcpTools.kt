package fitai.backend.adapters.`in`.mcp.profile

import fitai.backend.core.application.commands.profile.SaveProfileCommand
import fitai.backend.core.application.commands.profile.SaveProfileCommandHandler
import fitai.backend.core.application.queries.profile.GetProfileQuery
import fitai.backend.core.application.queries.profile.GetProfileQueryHandler
import fitai.backend.adapters.`in`.profile.SaveProfileResponse
import fitai.backend.adapters.`in`.profile.UserProfileResponse
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component

@Component
class ProfileMcpTools(
    private val getProfile: GetProfileQueryHandler,
    private val saveProfile: SaveProfileCommandHandler,
) : ProfileMcpApi {
    @McpTool(
        name = "get_profile",
        description = "Get the authenticated user's onboarding profile. If it is missing, ask the user for their onboarding values."
    )
    override fun getProfile(): UserProfileResponse {
        val userId = currentUserId()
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

    @McpTool(
        name = "save_profile",
        description = "Create or update the authenticated user's onboarding profile. Ask for gender, weight and strength values; never invent them."
    )
    override fun saveProfile(
        @McpToolParam(description = "male or female") gender: String,
        @McpToolParam(description = "Body weight in kilograms, from 20 to 400") weightKg: Int,
        @McpToolParam(
            description = "Maximum push-ups, from 0 to 1000; omit if unknown",
            required = false
        ) maxPushUps: Int?,
        @McpToolParam(
            description = "Bench press in kilograms, from 0 to 1000; omit if unknown",
            required = false
        ) benchPressKg: Int?,
        @McpToolParam(
            description = "Barbell squat in kilograms, from 0 to 1000; omit if unknown",
            required = false
        ) squatKg: Int?,
    ): SaveProfileResponse {
        val command = SaveProfileCommand(
            userId = currentUserId(),
            gender = gender,
            weightKg = weightKg,
            maxPushUps = maxPushUps,
            benchPressKg = benchPressKg,
            squatKg = squatKg,
        )
        return saveProfile.handle(command)
            .fold(
                onSuccess = { SaveProfileResponse(it) },
                onFailure = { throw IllegalArgumentException(it.message) }
            )
    }

    private fun currentUserId(): String {
        val authentication = SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken
            ?: error("Authenticated user required")
        return authentication.token.subject?.takeIf { it.isNotBlank() }
            ?: error("Authenticated user required")
    }
}

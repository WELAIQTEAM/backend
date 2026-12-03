package fitai.backend.adapters.`in`.mcp.profile

import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.profile.SaveProfileResponse
import fitai.backend.core.application.commands.profile.SaveProfileCommand
import fitai.backend.core.application.commands.profile.SaveProfileCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class SaveProfileMcpTool(
    private val saveProfile: SaveProfileCommandHandler,
) {
    @McpTool(
        name = "save_profile",
        description = "Create or update the authenticated user's onboarding profile. Ask for gender, weight and strength values; never invent them."
    )
    fun saveProfile(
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
            userId = currentMcpUserId(),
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
}

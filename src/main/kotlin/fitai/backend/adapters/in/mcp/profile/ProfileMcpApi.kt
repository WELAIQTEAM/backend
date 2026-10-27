package fitai.backend.adapters.`in`.mcp.profile

import fitai.backend.adapters.`in`.profile.SaveProfileResponse
import fitai.backend.adapters.`in`.profile.UserProfileResponse
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam

/** MCP contract for the authenticated user's profile. */
interface ProfileMcpApi {
    @McpTool(name = "get_profile", description = "Get the authenticated user's onboarding profile. If it is missing, ask the user for their onboarding values.")
    fun getProfile(): UserProfileResponse

    @McpTool(name = "save_profile", description = "Create or update the authenticated user's onboarding profile. Ask for gender, weight and strength values; never invent them.")
    fun saveProfile(
        @McpToolParam(description = "male or female") gender: String,
        @McpToolParam(description = "Body weight in kilograms, from 20 to 400") weightKg: Int,
        @McpToolParam(description = "Maximum push-ups, from 0 to 1000; omit if unknown", required = false) maxPushUps: Int?,
        @McpToolParam(description = "Bench press in kilograms, from 0 to 1000; omit if unknown", required = false) benchPressKg: Int?,
        @McpToolParam(description = "Barbell squat in kilograms, from 0 to 1000; omit if unknown", required = false) squatKg: Int?,
    ): SaveProfileResponse
}

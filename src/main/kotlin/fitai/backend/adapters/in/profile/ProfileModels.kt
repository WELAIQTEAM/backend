package fitai.backend.adapters.`in`.profile

/** Response models shared by the HTTP and MCP profile adapters. */
data class UserProfileResponse(
    val id: String,
    val gender: String,
    val weightKg: Int,
    val maxPushUps: Int?,
    val benchPressKg: Int?,
    val squatKg: Int?,
)

data class SaveProfileResponse(val id: String)

data class ProfileErrorResponse(val detail: String)

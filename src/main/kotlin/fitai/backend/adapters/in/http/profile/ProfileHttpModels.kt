package fitai.backend.adapters.`in`.http.profile

data class SaveProfileRequest(
    val gender: String,
    val weightKg: Int,
    val maxPushUps: Int? = null,
    val benchPressKg: Int? = null,
    val squatKg: Int? = null,
)

data class UserProfileResponse(
    val id: String,
    val gender: String,
    val weightKg: Int,
    val maxPushUps: Int?,
    val benchPressKg: Int?,
    val squatKg: Int?,
)

data class ProfileResponse(val profile: UserProfileResponse)

data class SaveProfileResponse(val id: String)

data class ProfileErrorResponse(val detail: String)

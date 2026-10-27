package fitai.backend.adapters.`in`.http.profile

typealias UserProfileResponse = fitai.backend.adapters.`in`.profile.UserProfileResponse
typealias SaveProfileResponse = fitai.backend.adapters.`in`.profile.SaveProfileResponse
typealias ProfileErrorResponse = fitai.backend.adapters.`in`.profile.ProfileErrorResponse

data class SaveProfileRequest(
    val gender: String,
    val weightKg: Int,
    val maxPushUps: Int? = null,
    val benchPressKg: Int? = null,
    val squatKg: Int? = null,
)

package fitai.backend.core.application.queries.profile

data class ProfileDto(
    val id: String,
    val gender: String,
    val weightKg: Int,
    val maxPushUps: Int?,
    val benchPressKg: Int?,
    val squatKg: Int?,
)

data class GetProfileResponse(val profile: ProfileDto?)

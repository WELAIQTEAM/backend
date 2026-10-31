package fitai.backend.adapters.`in`.http.profile

import io.swagger.v3.oas.annotations.media.Schema

typealias UserProfileResponse = fitai.backend.adapters.`in`.profile.UserProfileResponse
typealias SaveProfileResponse = fitai.backend.adapters.`in`.profile.SaveProfileResponse
typealias ProfileErrorResponse = fitai.backend.adapters.`in`.profile.ProfileErrorResponse

data class SaveProfileRequest(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val gender: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val weightKg: Int,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val maxPushUps: Int? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val benchPressKg: Int? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val squatKg: Int? = null,
)

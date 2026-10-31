package fitai.backend.adapters.`in`.profile

import com.fasterxml.jackson.annotation.JsonInclude
import io.swagger.v3.oas.annotations.media.Schema

/** Response models shared by the HTTP and MCP profile adapters. */
@JsonInclude(JsonInclude.Include.NON_NULL)
data class UserProfileResponse(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val gender: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val weightKg: Int,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val maxPushUps: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val benchPressKg: Int?,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val squatKg: Int?,
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class SaveProfileResponse(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: String)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ProfileErrorResponse(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val detail: String)

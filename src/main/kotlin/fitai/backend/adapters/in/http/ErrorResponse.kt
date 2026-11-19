package fitai.backend.adapters.`in`.http

import fitai.backend.shared.domain.DomainError
import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "An API error. Metadata fields depend on the error code.")
data class ErrorResponse(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "workout.already_in_progress", description = "Stable machine-readable error code") val code: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "Finish the current workout before starting another one") val detail: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Error-specific context; for workout.already_in_progress, workoutId identifies the active workout", example = "{\"workoutId\":\"a5b3e6d8-50c5-4a77-85af-0c8b59d8012c\"}") val meta: Map<String, String> = emptyMap(),
) {
    constructor(error: DomainError) : this(error.code, error.message, error.metadata)
}

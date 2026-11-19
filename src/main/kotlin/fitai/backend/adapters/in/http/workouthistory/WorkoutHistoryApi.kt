package fitai.backend.adapters.`in`.http.workouthistory

import fitai.backend.adapters.`in`.http.ErrorResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam

@Tag(name = "Workout history")
@RequestMapping("/api/v1/workout-history")
interface WorkoutHistoryApi {
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Workout history", content = [Content(mediaType = "application/json", array = ArraySchema(schema = Schema(implementation = WorkoutHistoryResponse::class)))]),
        ApiResponse(responseCode = "422", description = "Invalid request", content = [Content(mediaType = "application/json", schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @GetMapping
    @Operation(
        summary = "List finished workouts by start time",
        description = "Both bounds are inclusive. Times are Unix milliseconds. Results are ordered by start time descending, then ID ascending."
    )
    fun list(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @RequestParam("started_from_ms") startedFromMs: Long,
        @RequestParam("started_to_ms") startedToMs: Long,
        @RequestParam(name = "limit", defaultValue = "50") limit: Int,
        @RequestParam(name = "offset", defaultValue = "0") offset: Int,
    ): ResponseEntity<*>
}

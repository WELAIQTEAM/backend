package fitai.backend.adapters.`in`.http.progress

import fitai.backend.adapters.`in`.http.ErrorResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import java.util.UUID

@Tag(name = "Progress")
@RequestMapping("/api/v1/progress")
interface ProgressApi {
    @GetMapping("/summary")
    @Operation(summary = "Get progress summary", description = "Periods: week, month, three_months, all_time; bounds use UTC.")
    @ApiResponses(ApiResponse(responseCode = "200", description = "Progress summary", content = [Content(schema = Schema(implementation = ProgressSummaryResponse::class))]),
        ApiResponse(responseCode = "422", description = "Invalid period", content = [Content(schema = Schema(implementation = ErrorResponse::class))]))
    fun summary(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @RequestParam period: String): ResponseEntity<*>

    @GetMapping("/exercises")
    @Operation(summary = "List performed exercises and chart data")
    @ApiResponses(ApiResponse(responseCode = "200", description = "Exercise page", content = [Content(schema = Schema(implementation = ExerciseProgressPageResponse::class))]),
        ApiResponse(responseCode = "422", description = "Invalid period, limit or cursor", content = [Content(schema = Schema(implementation = ErrorResponse::class))]))
    fun exercises(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @RequestParam period: String,
        @RequestParam(defaultValue = "20") limit: Int, @RequestParam(required = false) cursor: String?): ResponseEntity<*>

    @GetMapping("/exercises/{exercise_id}")
    @Operation(summary = "Get exercise progress and all-time personal best")
    @ApiResponses(ApiResponse(responseCode = "200", description = "Exercise progress", content = [Content(schema = Schema(implementation = ExerciseProgressResponse::class))]),
        ApiResponse(responseCode = "404", description = "Exercise not found", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "422", description = "Invalid period", content = [Content(schema = Schema(implementation = ErrorResponse::class))]))
    fun detail(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable("exercise_id") exerciseId: UUID, @RequestParam period: String): ResponseEntity<*>

    @GetMapping("/exercises/{exercise_id}/sets")
    @Operation(summary = "List performed sets for an exercise")
    @ApiResponses(ApiResponse(responseCode = "200", description = "Set page", content = [Content(schema = Schema(implementation = ExerciseSetPageResponse::class))]),
        ApiResponse(responseCode = "404", description = "Exercise not found", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "422", description = "Invalid period, limit or cursor", content = [Content(schema = Schema(implementation = ErrorResponse::class))]))
    fun sets(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable("exercise_id") exerciseId: UUID,
        @RequestParam period: String, @RequestParam(defaultValue = "20") limit: Int, @RequestParam(required = false) cursor: String?): ResponseEntity<*>
}

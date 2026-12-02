package fitai.backend.adapters.`in`.http.program

import fitai.backend.adapters.`in`.http.ErrorResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import java.util.UUID

@Tag(name = "Training programs")
@RequestMapping("/api/v1/programs")
interface ProgramApi {
    @PostMapping
    @Operation(summary = "Create a draft program", responses = [
        ApiResponse(responseCode = "201", content = [Content(schema = Schema(implementation = ProgramResponse::class))]),
        ApiResponse(responseCode = "404", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "409", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "422", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    fun create(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @RequestBody body: CreateProgramRequest,
    ): ResponseEntity<*>

    @GetMapping
    @Operation(summary = "List programs", responses = [
        ApiResponse(responseCode = "200", content = [Content(array = io.swagger.v3.oas.annotations.media.ArraySchema(schema = Schema(implementation = ProgramResponse::class)))]),
        ApiResponse(responseCode = "404", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "409", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "422", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    fun list(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @RequestParam(required = false) status: String?,
    ): ResponseEntity<*>

    @GetMapping("/{programId}")
    @Operation(summary = "Get program and progress", responses = [
        ApiResponse(responseCode = "200", content = [Content(schema = Schema(implementation = ProgramResponse::class))]),
        ApiResponse(responseCode = "404", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "409", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "422", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    fun get(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable programId: UUID,
    ): ResponseEntity<*>

    @PostMapping("/{programId}/activate")
    @Operation(summary = "Activate a prepared draft", responses = [
        ApiResponse(responseCode = "200", content = [Content(schema = Schema(implementation = ProgramResponse::class))]),
        ApiResponse(responseCode = "404", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "409", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "422", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    fun activate(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable programId: UUID,
    ): ResponseEntity<*>

    @PostMapping("/{programId}/end-early")
    @Operation(summary = "End a program and skip remaining scheduled workouts", responses = [
        ApiResponse(responseCode = "200", content = [Content(schema = Schema(implementation = ProgramResponse::class))]),
        ApiResponse(responseCode = "404", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "409", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "422", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    fun endEarly(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable programId: UUID,
    ): ResponseEntity<*>

    @PostMapping("/{programId}/replace")
    @Operation(summary = "Replace an open program with a prepared draft", responses = [
        ApiResponse(responseCode = "200", content = [Content(schema = Schema(implementation = ReplacementResponse::class))]),
        ApiResponse(responseCode = "404", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "409", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "422", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    fun replace(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable programId: UUID,
        @RequestBody body: ReplaceProgramRequest,
        @RequestHeader("Idempotency-Key") key: String,
    ): ResponseEntity<*>
}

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
    @Operation(summary = "List current programs (draft and active)", responses = [
        ApiResponse(responseCode = "200", content = [Content(array = io.swagger.v3.oas.annotations.media.ArraySchema(schema = Schema(implementation = ProgramResponse::class)))]),
        ApiResponse(responseCode = "404", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "409", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "422", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    fun list(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @Parameter(description = "Repeat status for OR. Omit for all programs.",
            array = io.swagger.v3.oas.annotations.media.ArraySchema(schema = Schema(allowableValues = ["draft", "active"])))
        @RequestParam(required = false) status: List<String>?,
        @Parameter(description = "Exact author provider. Includes original_prompt_preview when available.")
        @RequestParam(name = "created_by", required = false) createdBy: String?,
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

    @PostMapping("/{programId}/replace")
    @Operation(summary = "Replace an active program with a prepared draft or another active program", responses = [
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

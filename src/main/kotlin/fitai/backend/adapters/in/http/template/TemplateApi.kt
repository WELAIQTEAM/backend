package fitai.backend.adapters.`in`.http.template

import fitai.backend.core.domain.model.program.ProgramSchedule
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import java.time.LocalDate
import java.util.UUID
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import fitai.backend.adapters.`in`.http.ErrorResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import org.springframework.security.core.annotation.AuthenticationPrincipal

@RequestMapping("/api/v1/programs/{programId}")
@ApiResponse(responseCode = "404", description = "Program or template not found", content = [Content(schema = Schema(implementation = ErrorResponse::class))])
@ApiResponse(responseCode = "422", description = "Invalid request", content = [Content(schema = Schema(implementation = ErrorResponse::class))])
interface TemplateApi {
    @Operation(summary = "Create a workout template")
    @ApiResponse(responseCode = "201", content = [Content(schema = Schema(implementation = TemplateResponse::class))])
    @PostMapping("/workout-templates")
    fun create(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable programId: UUID,
        @RequestBody body: TemplateRequest): ResponseEntity<*>

    @Operation(summary = "Update template defaults")
    @ApiResponse(responseCode = "200", content = [Content(schema = Schema(implementation = TemplateResponse::class))])
    @PutMapping("/workout-templates/{templateId}")
    fun update(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable programId: UUID,
        @PathVariable templateId: UUID, @RequestBody body: TemplateRequest): ResponseEntity<*>

    @Operation(summary = "Read template defaults")
    @ApiResponse(responseCode = "200", content = [Content(schema = Schema(implementation = TemplateResponse::class))])
    @GetMapping("/workout-templates/{templateId}")
    fun get(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable programId: UUID,
        @PathVariable templateId: UUID): ResponseEntity<*>

    @Operation(summary = "Preview templates with targets from the latest completed workout")
    @ApiResponse(responseCode = "200", content = [Content(schema = Schema(implementation = TemplatePreviewResponse::class))])
    @GetMapping("/workout-templates")
    fun list(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable programId: UUID,
        @RequestParam(required = false) date: LocalDate?): ResponseEntity<*>

    @Operation(summary = "Set weekdays and ordered template cycle")
    @ApiResponse(responseCode = "200", content = [Content(schema = Schema(implementation = ProgramSchedule::class))])
    @PutMapping("/schedule")
    fun schedule(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable programId: UUID,
        @RequestBody body: ProgramScheduleRequest): ResponseEntity<*>
}

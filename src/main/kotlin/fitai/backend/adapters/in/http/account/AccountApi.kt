package fitai.backend.adapters.`in`.http.account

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
import org.springframework.web.bind.annotation.DeleteMapping

@Tag(name = "Account")
interface AccountApi {
    @Operation(summary = "Delete the authenticated account and queue its FitAI data for erasure")
    @ApiResponse(responseCode = "202", description = "Logto account deleted, data erasure queued", content = [Content()])
    @ApiResponse(responseCode = "401", description = "Authentication required",
        content = [Content(schema = Schema(implementation = ErrorResponse::class))])
    @ApiResponse(responseCode = "503", description = "Deletion request saved, Logto call will be retried",
        content = [Content(schema = Schema(implementation = ErrorResponse::class))])
    @DeleteMapping("/api/v1/me")
    fun delete(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt): ResponseEntity<Any>
}

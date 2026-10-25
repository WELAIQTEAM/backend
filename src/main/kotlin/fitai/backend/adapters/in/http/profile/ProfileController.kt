package fitai.backend.adapters.`in`.http.profile

import fitai.backend.core.application.commands.profile.SaveProfileCommand
import fitai.backend.core.application.commands.profile.SaveProfileHandler
import fitai.backend.core.application.queries.profile.GetProfileQuery
import fitai.backend.shared.domain.DomainResult
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/me")
class ProfileController(
    private val getProfile: GetProfileQuery,
    private val saveProfile: SaveProfileHandler,
) {
    @Operation(summary = "Get the authenticated user's onboarding profile")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Profile", content = [Content(schema = Schema(implementation = ProfileResponse::class))]),
        ApiResponse(responseCode = "404", description = "Profile not found", content = [Content(schema = Schema(implementation = ProfileErrorResponse::class))]),
    ])
    @GetMapping
    fun get(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt): ResponseEntity<Any> {
        val userId = requireNotNull(jwt.subject)
        val result = getProfile.handle(userId)
        val profile = result.profile
            ?: return ResponseEntity.status(404).body(ProfileErrorResponse("Profile not found"))
        return ResponseEntity.ok(ProfileResponse(
            UserProfileResponse(
                profile.id,
                profile.gender,
                profile.weightKg,
                profile.maxPushUps,
                profile.benchPressKg,
                profile.squatKg,
            ),
        ))
    }

    @Operation(summary = "Create or update the authenticated user's onboarding profile")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Saved profile ID", content = [Content(schema = Schema(implementation = SaveProfileResponse::class))]),
        ApiResponse(responseCode = "422", description = "Invalid profile values", content = [Content(schema = Schema(implementation = ProfileErrorResponse::class))]),
    ])
    @PutMapping
    fun put(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @RequestBody body: SaveProfileRequest): ResponseEntity<Any> {
        val userId = requireNotNull(jwt.subject)
        return when (val result = saveProfile.handle(SaveProfileCommand(
            userId,
            body.gender,
            body.weightKg,
            body.maxPushUps,
            body.benchPressKg,
            body.squatKg,
        ))) {
            is DomainResult.Success -> ResponseEntity.ok(SaveProfileResponse(result.value))
            is DomainResult.Failure -> ResponseEntity.status(422).body(ProfileErrorResponse(result.error.message))
        }
    }
}

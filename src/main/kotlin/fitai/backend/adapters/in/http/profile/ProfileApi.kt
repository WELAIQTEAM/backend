package fitai.backend.adapters.`in`.http.profile

import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import fitai.backend.adapters.`in`.profile.ProfileErrorResponse
import fitai.backend.adapters.`in`.profile.SaveProfileResponse
import fitai.backend.adapters.`in`.profile.UserProfileResponse
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping

/** HTTP contract for the authenticated user's profile. */
@Tag(name = "Profile")
@RequestMapping("/api/v1/me")
interface ProfileApi {
    @Operation(summary = "Get the authenticated user's onboarding profile")
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "Profile",
                content = [Content(schema = Schema(implementation = UserProfileResponse::class))]
            ),
            ApiResponse(
                responseCode = "404",
                description = "Profile not found",
                content = [Content(schema = Schema(implementation = ProfileErrorResponse::class))]
            ),
        ]
    )
    @GetMapping
    fun get(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt): ResponseEntity<UserProfileResponse>

    @Operation(summary = "Create or update the authenticated user's onboarding profile")
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "Saved profile ID",
                content = [Content(schema = Schema(implementation = SaveProfileResponse::class))]
            ),
            ApiResponse(
                responseCode = "422",
                description = "Invalid profile values",
                content = [Content(schema = Schema(implementation = ProfileErrorResponse::class))]
            ),
        ]
    )
    @PutMapping
    fun put(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @RequestBody body: SaveProfileRequest,
    ): ResponseEntity<SaveProfileResponse>
}

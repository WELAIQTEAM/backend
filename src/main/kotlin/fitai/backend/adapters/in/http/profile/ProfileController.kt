package fitai.backend.adapters.`in`.http.profile

import fitai.backend.core.application.commands.profile.SaveProfileCommand
import fitai.backend.core.application.commands.profile.SaveProfileHandler
import fitai.backend.core.application.queries.profile.GetProfileQuery
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.fold
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.RestController

@RestController
class ProfileController(
    private val getProfile: GetProfileQuery,
    private val saveProfile: SaveProfileHandler,
) : ProfileApi {
    override fun get(jwt: Jwt): ResponseEntity<Any> {
        val userId = requireNotNull(jwt.subject)
        val result = getProfile.handle(userId)
        val profile = result.profile
            ?: return ResponseEntity.status(404).body(ProfileErrorResponse("Profile not found"))
        val response =
            UserProfileResponse(
                profile.id,
                profile.gender,
                profile.weightKg,
                profile.maxPushUps,
                profile.benchPressKg,
                profile.squatKg,
            )

        return ResponseEntity.ok(response)
    }

    override fun put(jwt: Jwt, body: SaveProfileRequest): ResponseEntity<Any> {
        val userId = requireNotNull(jwt.subject)
        return saveProfile.handle(
            SaveProfileCommand(
                userId,
                body.gender,
                body.weightKg,
                body.maxPushUps,
                body.benchPressKg,
                body.squatKg,
            )
        ).fold(
            onSuccess = {
                ResponseEntity.ok(SaveProfileResponse(it))
            },
            onFailure = {
                ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(ProfileErrorResponse(it.message))
            }
        )
    }
}

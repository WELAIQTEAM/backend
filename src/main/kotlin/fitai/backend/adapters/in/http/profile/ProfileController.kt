package fitai.backend.adapters.`in`.http.profile

import fitai.backend.core.application.commands.profile.SaveProfileCommand
import fitai.backend.core.application.commands.profile.SaveProfileCommandHandler
import fitai.backend.core.application.queries.profile.GetProfileQuery
import fitai.backend.core.application.queries.profile.GetProfileQueryHandler
import fitai.backend.shared.domain.fold
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.RestController

@RestController
class ProfileController(
    private val getProfileQueryHandler: GetProfileQueryHandler,
    private val saveProfileCommandHandler: SaveProfileCommandHandler,
) : ProfileApi {
    override fun get(jwt: Jwt): ResponseEntity<UserProfileResponse> {
        val userId = requireNotNull(jwt.subject)

        return getProfileQueryHandler.handle(GetProfileQuery(userId = userId))
            .fold(
                onSuccess = {
                    ResponseEntity.ok(
                        UserProfileResponse(it.id, it.gender, it.weightKg, it.maxPushUps, it.benchPressKg, it.squatKg)
                    )
                },
                onFailure = {
                    throw ProfileHttpException(HttpStatus.NOT_FOUND, it.message)
                }
            )
    }

    override fun put(jwt: Jwt, body: SaveProfileRequest): ResponseEntity<SaveProfileResponse> {
        val userId = requireNotNull(jwt.subject)
        val command = SaveProfileCommand(
            userId = userId,
            gender = body.gender,
            weightKg = body.weightKg,
            maxPushUps = body.maxPushUps,
            benchPressKg = body.benchPressKg,
            squatKg = body.squatKg,
        )

        return saveProfileCommandHandler.handle(command).fold(
            onSuccess = {
                ResponseEntity.ok(SaveProfileResponse(it))
            },
            onFailure = {
                throw ProfileHttpException(HttpStatus.UNPROCESSABLE_CONTENT, it.message)
            }
        )
    }
}

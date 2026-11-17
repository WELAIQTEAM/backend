package fitai.backend.core.application.commands.profile

import fitai.backend.core.domain.model.profile.UserProfile
import fitai.backend.core.ports.profile.ProfileRepository
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.fold
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class SaveProfileCommand(
    val userId: String,
    val gender: String,
    val weightKg: Int,
    val maxPushUps: Int?,
    val benchPressKg: Int?,
    val squatKg: Int?,
)

@Service
class SaveProfileCommandHandler(
    private val profileRepository: ProfileRepository
) {
    @Transactional
    fun handle(command: SaveProfileCommand): DomainResult<String> {
        return UserProfile.create(
            command.userId,
            command.gender,
            command.weightKg,
            command.maxPushUps,
            command.benchPressKg,
            command.squatKg,
        ).fold(
            onSuccess = {
                profileRepository.save(it)
                DomainResult.success(it.id)
            },
            onFailure = {
                DomainResult.failure(it)
            }
        )
    }
}

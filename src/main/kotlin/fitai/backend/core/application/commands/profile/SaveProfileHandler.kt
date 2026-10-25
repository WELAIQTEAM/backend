package fitai.backend.core.application.commands.profile

import fitai.backend.core.domain.model.profile.UserProfile
import fitai.backend.core.ports.profile.ProfileRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class SaveProfileHandler(private val profiles: ProfileRepository) {
    @Transactional
    fun handle(command: SaveProfileCommand): DomainResult<String> {
        return when (val result = UserProfile.create(
            command.userId,
            command.gender,
            command.weightKg,
            command.maxPushUps,
            command.benchPressKg,
            command.squatKg,
        )) {
            is DomainResult.Failure -> result
            is DomainResult.Success -> {
                profiles.save(result.value)
                DomainResult.success(result.value.id)
            }
        }
    }
}

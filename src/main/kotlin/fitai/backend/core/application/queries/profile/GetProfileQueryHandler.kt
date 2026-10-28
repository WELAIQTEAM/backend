package fitai.backend.core.application.queries.profile

import fitai.backend.core.ports.profile.ProfileRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class GetProfileQueryHandler(private val profiles: ProfileRepository) {
    @Transactional(readOnly = true)
    fun handle(query: GetProfileQuery): DomainResult<ProfileDto> {
        val profile = profiles.findById(query.userId)
            ?: return DomainResult.failure("profile.not_found", "Profile not found")
        return DomainResult.success(
            ProfileDto(profile.id, profile.gender.wireValue, profile.weightKg, profile.maxPushUps, profile.benchPressKg, profile.squatKg)
        )
    }
}

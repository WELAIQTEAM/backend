package fitai.backend.core.application.queries.profile

import fitai.backend.core.ports.profile.ProfileRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class GetProfileQuery(val userId: String)

@Service
class GetProfileQueryHandler(private val profileRepository: ProfileRepository) {
    @Transactional(readOnly = true)
    fun handle(query: GetProfileQuery): DomainResult<ProfileDto> {
        val profile = profileRepository.findById(query.userId)
            ?: return DomainResult.failure("profile.not_found", "Profile not found")
        return DomainResult.success(
            ProfileDto(
                id = profile.id,
                gender = profile.gender.wireValue,
                weightKg = profile.weightKg,
                maxPushUps = profile.maxPushUps,
                benchPressKg = profile.benchPressKg,
                squatKg = profile.squatKg,
            ),
        )
    }
}

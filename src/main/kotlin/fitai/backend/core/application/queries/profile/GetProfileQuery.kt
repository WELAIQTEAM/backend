package fitai.backend.core.application.queries.profile

import fitai.backend.core.ports.profile.ProfileRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class GetProfileQuery(private val profiles: ProfileRepository) {
    @Transactional(readOnly = true)
    fun handle(userId: String): GetProfileResponse {
        val profile = profiles.findById(userId)?.let {
            ProfileDto(it.id, it.gender.wireValue, it.weightKg, it.maxPushUps, it.benchPressKg, it.squatKg)
        }
        return GetProfileResponse(profile)
    }
}

package fitai.backend.core.ports.profile

import fitai.backend.core.domain.model.profile.UserProfile

interface ProfileRepository {
    fun findById(userId: String): UserProfile?

    fun save(profile: UserProfile)
}

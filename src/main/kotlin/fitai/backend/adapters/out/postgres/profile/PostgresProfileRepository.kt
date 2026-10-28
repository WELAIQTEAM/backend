package fitai.backend.adapters.out.postgres.profile

import fitai.backend.adapters.out.postgres.profile.model.UserJpaEntity
import fitai.backend.core.domain.model.profile.UserProfile
import fitai.backend.core.ports.profile.ProfileRepository
import org.springframework.stereotype.Repository

@Repository
class PostgresProfileRepository(
    private val jpa: UserJpaRepository
) : ProfileRepository {
    override fun findById(userId: String): UserProfile? {
        val entity = jpa.findById(userId)
        return if (entity.isPresent) entity.get().toDomain() else null
    }

    override fun save(profile: UserProfile) {
        val entity = jpa.findById(profile.id).orElseGet { UserJpaEntity.fromDomain(profile) }
        entity.updateFrom(profile)
        jpa.save(entity)
    }
}

package fitai.backend.adapters.out.postgres.profile

import fitai.backend.adapters.out.postgres.profile.model.UserJpaEntity
import org.springframework.data.jpa.repository.JpaRepository

interface UserJpaRepository : JpaRepository<UserJpaEntity, String>

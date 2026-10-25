package fitai.backend.adapters.out.postgres.profile

import org.springframework.data.jpa.repository.JpaRepository

interface UserJpaRepository : JpaRepository<UserJpaEntity, String>

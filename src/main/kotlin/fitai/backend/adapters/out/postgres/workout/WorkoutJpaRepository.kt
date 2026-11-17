package fitai.backend.adapters.out.postgres.workout

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.repository.Repository
import java.util.UUID

interface WorkoutJpaRepository : Repository<WorkoutJpaEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_READ)
    fun findFirstByUserIdAndStartedAtIsNotNullAndFinishedAtIsNullOrderByStartedAt(userId: String): WorkoutJpaEntity?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findWithLockByIdAndUserId(id: UUID, userId: String): WorkoutJpaEntity?

    fun findByIdAndUserId(id: UUID, userId: String): WorkoutJpaEntity?
}

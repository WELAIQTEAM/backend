package fitai.backend.core.application.queries.workout

import fitai.backend.core.ports.workout.WorkoutReadRepository
import fitai.backend.shared.domain.DomainResult
import java.util.UUID
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class GetCompletionPreviewQuery(val userId: String, val workoutId: UUID)

@Service
class GetCompletionPreviewQueryHandler(
    private val workoutRepository: WorkoutReadRepository
) {
    @Transactional(readOnly = true)
    fun handle(query: GetCompletionPreviewQuery): DomainResult<CompletionPreviewDetail> {
        val preview = workoutRepository.completionPreview(query.userId, query.workoutId)
            ?: return DomainResult.failure("workout.not_found", "Workout not found")
        return DomainResult.success(preview)
    }
}

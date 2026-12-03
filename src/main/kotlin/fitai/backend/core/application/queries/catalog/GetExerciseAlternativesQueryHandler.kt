package fitai.backend.core.application.queries.catalog

import fitai.backend.core.ports.catalog.CatalogReadRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class GetExerciseAlternativesQuery(val exerciseId: UUID)

@Service
class GetExerciseAlternativesQueryHandler(private val catalogReadRepository: CatalogReadRepository) {
    @Transactional(readOnly = true)
    fun handle(query: GetExerciseAlternativesQuery): DomainResult<List<ExerciseAlternativeView>> {
        val alternatives = catalogReadRepository.alternatives(query.exerciseId)
            ?: return DomainResult.failure("catalog.exercise.not_found", "Resource not found")
        return DomainResult.success(alternatives)
    }
}

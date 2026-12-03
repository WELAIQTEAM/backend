package fitai.backend.core.application.queries.catalog

import fitai.backend.core.ports.catalog.CatalogReadRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class SearchExercisesQuery(
    val query: String?,
    val categoryId: Int?,
    val muscleId: Int?,
    val measurementType: String?,
    val limit: Int,
    val offset: Int,
)

@Service
class SearchExercisesQueryHandler(private val catalogReadRepository: CatalogReadRepository) {
    @Transactional(readOnly = true)
    fun handle(query: SearchExercisesQuery): List<ExerciseSummaryView> =
        catalogReadRepository.exercises(query)
}

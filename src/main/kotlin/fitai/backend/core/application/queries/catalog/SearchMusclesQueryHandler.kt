package fitai.backend.core.application.queries.catalog

import fitai.backend.core.ports.catalog.CatalogReadRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class SearchMusclesQuery(val query: String?, val limit: Int)

@Service
class SearchMusclesQueryHandler(private val catalogReadRepository: CatalogReadRepository) {
    @Transactional(readOnly = true)
    fun handle(query: SearchMusclesQuery): List<MuscleView> =
        catalogReadRepository.searchMuscles(query.query, query.limit)
}

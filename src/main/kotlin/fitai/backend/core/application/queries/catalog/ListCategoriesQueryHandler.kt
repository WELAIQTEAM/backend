package fitai.backend.core.application.queries.catalog

import fitai.backend.core.ports.catalog.CatalogReadRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data object ListCategoriesQuery

@Service
class ListCategoriesQueryHandler(private val catalogReadRepository: CatalogReadRepository) {
    @Transactional(readOnly = true)
    fun handle(query: ListCategoriesQuery): List<CategoryView> =
        catalogReadRepository.categories()
}

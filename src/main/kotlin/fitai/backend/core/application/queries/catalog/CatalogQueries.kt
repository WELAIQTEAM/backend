package fitai.backend.core.application.queries.catalog

import fitai.backend.core.ports.catalog.CatalogReadRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class CatalogQueries(private val reads: CatalogReadRepository) {
    @Transactional(readOnly = true)
    fun categories() = reads.categories()

    @Transactional(readOnly = true)
    fun muscles() = reads.muscles()

    @Transactional(readOnly = true)
    fun searchMuscles(query: String?, limit: Int) = reads.searchMuscles(query, limit)

    @Transactional(readOnly = true)
    fun exercises(search: ExerciseSearch) = reads.exercises(search)

    @Transactional(readOnly = true)
    fun exercise(id: UUID) = reads.exercise(id)

    @Transactional(readOnly = true)
    fun alternatives(id: UUID) = reads.alternatives(id)
}

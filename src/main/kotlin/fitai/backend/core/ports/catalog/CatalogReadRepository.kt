package fitai.backend.core.ports.catalog

import fitai.backend.core.application.queries.catalog.*
import java.util.UUID

interface CatalogReadRepository {
    fun categories(): List<CategoryView>
    fun muscles(): List<MuscleView>
    fun searchMuscles(query: String?, limit: Int): List<MuscleView>
    fun exercises(search: SearchExercisesQuery): List<ExerciseSummaryView>
    fun exercise(id: UUID): ExerciseDetailView?
    fun exercisesByIds(ids: Collection<UUID>): List<ExerciseDetailView>
    fun alternatives(id: UUID): List<ExerciseAlternativeView>?
}

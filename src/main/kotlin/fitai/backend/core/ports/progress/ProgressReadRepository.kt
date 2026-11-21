package fitai.backend.core.ports.progress

import fitai.backend.core.application.queries.progress.*
import java.math.BigDecimal
import java.util.UUID

interface ProgressReadRepository {
    fun firstWorkoutAt(userId: String): Long?
    fun volumeBuckets(userId: String, range: ProgressRange): List<BigDecimal>?
    fun bestExercises(userId: String, range: ProgressRange, limit: Int): List<ExerciseRow>
    fun exercisePage(userId: String, range: ProgressRange, key: ExercisePageKey?, limit: Int): List<ExerciseRow>
    fun exercise(userId: String, range: ProgressRange, id: UUID): ExerciseRow?
    fun points(userId: String, range: ProgressRange, ids: List<UUID>): Map<UUID, List<MetricPoint>>
    fun workoutCount(userId: String, range: ProgressRange, id: UUID): Long
    fun personalBest(userId: String, id: UUID): PersonalBest?
    fun sets(userId: String, range: ProgressRange, id: UUID, key: SetPageKey?, limit: Int): List<ExerciseSetView>
}

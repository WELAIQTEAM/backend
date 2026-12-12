package fitai.backend.core.application.workout

import fitai.backend.core.application.queries.catalog.ExerciseDetailView
import fitai.backend.core.application.queries.catalog.ExerciseMuscleView
import fitai.backend.core.application.queries.workout.*
import fitai.backend.core.application.queries.workout.ListWorkoutsQuery
import fitai.backend.core.application.queries.workout.ListWorkoutsQueryHandler
import fitai.backend.core.ports.workout.WorkoutReadRepository
import fitai.backend.core.ports.catalog.CatalogReadRepository
import fitai.backend.shared.domain.DomainResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import java.math.BigDecimal
import java.util.UUID

class ListWorkoutsQueryHandlerTest {
    private val repository = mock(WorkoutReadRepository::class.java)
    private val catalog = mock(CatalogReadRepository::class.java)
    private val handler = ListWorkoutsQueryHandler(repository, catalog)

    @Test
    fun `valid query forwards all filters and returns success`() {
        val programId = UUID.randomUUID()
        val result = handler.handle(ListWorkoutsQuery("user", listOf("finished", "in_progress"), limit = 10, offset = 2, programId = programId))

        assertEquals(DomainResult.success(emptyList<Any>()), result)
        verify(repository).list("user", listOf("finished", "in_progress"), limit = 10, offset = 2, programId = programId)
    }

    @Test
    fun `returns catalog details for planned and actual exercises per workout`() {
        val plannedId = UUID.randomUUID()
        val actualId = UUID.randomUUID()
        val muscle = ExerciseMuscleView(1, "primary", BigDecimal("100"))
        fun exercise(id: UUID) = ExerciseDetailView(id, "Exercise", 1, "reps", null, null, null, null, null, null, listOf(muscle))
        val summary = WorkoutSummary(UUID.randomUUID(), "Workout", java.time.Instant.EPOCH, null, null, UUID.randomUUID(), UUID.randomUUID())
        val workout = WorkoutDetail(summary,
            listOf(PlannedExerciseDetail(UUID.randomUUID(), plannedId, 0, null, emptyList())),
            listOf(ExerciseExecutionDetail(UUID.randomUUID(), null, actualId, "performed", 0, null, emptyList())))
        val query = ListWorkoutsQuery("user")
        `when`(repository.list("user", null, 50, 0)).thenReturn(listOf(workout))
        `when`(catalog.exercisesByIds(listOf(plannedId, actualId))).thenReturn(listOf(exercise(actualId), exercise(plannedId)))

        assertEquals(DomainResult.success(listOf(workout.copy(exercises = listOf(exercise(plannedId), exercise(actualId))))), handler.handle(query))
    }

    @Test
    fun `invalid filters return failures without querying repository`() {
        val cases = listOf(
            ListWorkoutsQuery("user", status = listOf("scheduled", "unknown")) to "workout.status.invalid",
            ListWorkoutsQuery("user", sort = "invalid") to "workout.sort.invalid",
            ListWorkoutsQuery("user", limit = 0) to "workout.limit.invalid",
            ListWorkoutsQuery("user", limit = 101) to "workout.limit.invalid",
            ListWorkoutsQuery("user", offset = -1) to "workout.offset.invalid",
        )
        cases.forEach { (query, code) ->
            assertEquals(code, (handler.handle(query) as DomainResult.Failure).error.code)
        }
        verifyNoInteractions(repository)
    }
}

package fitai.backend.core.application.workout

import fitai.backend.core.application.queries.workout.ListWorkoutHistoryQuery
import fitai.backend.core.application.queries.workout.ListWorkoutHistoryQueryHandler
import fitai.backend.core.ports.catalog.CatalogReadRepository
import fitai.backend.core.ports.workout.WorkoutReadRepository
import fitai.backend.shared.domain.DomainResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import java.time.Instant

class ListWorkoutHistoryQueryHandlerTest {
    private val repository = mock(WorkoutReadRepository::class.java)
    private val catalog = mock(CatalogReadRepository::class.java)
    private val handler = ListWorkoutHistoryQueryHandler(repository, catalog)
    private val from = Instant.ofEpochMilli(1000)
    private val to = Instant.ofEpochMilli(2000)

    @Test
    fun `valid query returns success and forwards pagination and bounds`() {
        val result = handler.handle(ListWorkoutHistoryQuery("user", from, to, 100, 10))
        assertEquals(DomainResult.success(emptyList<Any>()), result)
        verify(repository).history("user", from, to, 100, 10)
    }

    @Test
    fun `equal bounds select a single instant`() {
        assertEquals(DomainResult.success(emptyList<Any>()), handler.handle(ListWorkoutHistoryQuery("user", from, from, 50, 0)))
        verify(repository).history("user", from, from, 50, 0)
    }

    @Test
    fun `invalid filters return failure without querying storage`() {
        val cases = listOf(
            ListWorkoutHistoryQuery("user", to, from, 50, 0) to "workout.history.range.invalid",
            ListWorkoutHistoryQuery("user", from, to, 101, 0) to "workout.limit.invalid",
            ListWorkoutHistoryQuery("user", from, to, 50, -1) to "workout.offset.invalid",
        )
        cases.forEach { (query, code) ->
            assertEquals(code, (handler.handle(query) as DomainResult.Failure).error.code)
        }
        verifyNoInteractions(repository, catalog)
    }
}

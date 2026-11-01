package fitai.backend.core.application.workout

import fitai.backend.core.application.queries.workout.ListWorkoutsQuery
import fitai.backend.core.application.queries.workout.ListWorkoutsQueryHandler
import fitai.backend.core.ports.workout.WorkoutReadRepository
import fitai.backend.shared.domain.DomainResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import java.time.LocalDate

class ListWorkoutsQueryHandlerTest {
    private val repository = mock(WorkoutReadRepository::class.java)
    private val handler = ListWorkoutsQueryHandler(repository)

    @Test
    fun `valid query forwards all filters and returns success`() {
        val from = LocalDate.of(2026, 1, 1)
        val to = LocalDate.of(2026, 2, 1)
        val result = handler.handle(ListWorkoutsQuery("user", listOf("scheduled", "in_progress"), from, to, 10, 2))

        assertEquals(DomainResult.success(emptyList<Any>()), result)
        verify(repository).list("user", listOf("scheduled", "in_progress"), from, to, 10, 2)
    }

    @Test
    fun `invalid filters return failures without querying repository`() {
        val cases = listOf(
            ListWorkoutsQuery("user", status = listOf("scheduled", "unknown")) to "workout.status.invalid",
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

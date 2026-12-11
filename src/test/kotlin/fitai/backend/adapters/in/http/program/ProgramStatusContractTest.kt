package fitai.backend.adapters.`in`.http.program

import fitai.backend.core.application.queries.program.ListProgramsQuery
import fitai.backend.core.domain.model.program.ProgramStatus
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.getOrThrow
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ProgramStatusContractTest {
    @Test
    fun `responses and filters use the same lowercase status values`() {
        val mapper = JsonMapper.builder().build()
        val statuses = mapOf("draft" to ProgramStatus.DRAFT, "active" to ProgramStatus.ACTIVE,
            "closed" to ProgramStatus.CLOSED, "scheduled" to ProgramStatus.SCHEDULED)
        for ((value, status) in statuses) {
            assertEquals(mapper.writeValueAsString(value), mapper.writeValueAsString(status))
            assertEquals(status, ListProgramsQuery.fromFilter("user", value).getOrThrow().status)
        }
        assertNull(ListProgramsQuery.fromFilter("user", null).getOrThrow().status)
        val invalid = assertIs<DomainResult.Failure>(ListProgramsQuery.fromFilter("user", "ACTIVE"))
        assertEquals("program.status.invalid", invalid.error.code)
    }
}

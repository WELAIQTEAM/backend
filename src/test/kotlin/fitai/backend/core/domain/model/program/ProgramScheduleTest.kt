package fitai.backend.core.domain.model.program

import java.time.LocalDate
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProgramScheduleTest {
    @Test
    fun `partial first week starts at first template and continues across Monday`() {
        val templates = List(5) { UUID.randomUUID() }
        val schedule = ProgramSchedule(listOf(1, 3, 5), templates)
        val thursday = LocalDate.of(2026, 12, 3)
        val offsets = listOf(1L, 4L, 6L, 8L, 11L, 13L)
        val recommendations = offsets.map { schedule.recommended(thursday, 2, thursday.plusDays(it)) }
        assertEquals(templates + templates.first(), recommendations)
        assertNull(schedule.recommended(thursday, 2, thursday))
        assertNull(schedule.recommended(thursday, 2, thursday.minusDays(1)))
        assertNull(schedule.recommended(thursday, 2, thursday.plusDays(15)))
    }
}

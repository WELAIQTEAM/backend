package fitai.backend.core.domain.model.program

import fitai.backend.shared.domain.getOrThrow
import java.time.LocalDate
import java.util.UUID
import fitai.backend.shared.domain.DomainResult
import kotlin.test.assertIs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProgramScheduleTest {
    @Test
    fun `only valid schedules can be attached and caller mutations cannot change them`() {
        val program = TrainingProgram.draft("owner", "Plan", 2, listOf(ProgramPhase("Build", 2))).getOrThrow()
        val template = UUID.randomUUID()
        val available = setOf(template)
        val cycle = mutableListOf(template)
        for (days in listOf(emptyList(), listOf(0), listOf(8), listOf(1, 1))) {
            assertIs<DomainResult.Failure>(program.configureSchedule(days, cycle, available))
        }
        assertIs<DomainResult.Failure>(program.configureSchedule(listOf(1), emptyList(), available))
        assertIs<DomainResult.Failure>(program.configureSchedule(listOf(1), cycle, emptySet()))
        val configured = program.configureSchedule(listOf(5, 1), cycle, available).getOrThrow()
        cycle.clear()
        assertEquals(listOf(1, 5), configured.schedule.weekdays)
        assertEquals(listOf(template), configured.schedule.templateIds)
    }

    @Test
    fun `partial first week starts at first template and continues across Monday`() {
        val templates = List(5) { UUID.randomUUID() }
        val schedule = ProgramSchedule.create(listOf(1, 3, 5), templates).getOrThrow()
        val thursday = LocalDate.of(2026, 12, 3)
        val offsets = listOf(1L, 4L, 6L, 8L, 11L, 13L)
        val recommendations = offsets.map { schedule.recommended(thursday, thursday.plusDays(it)) }
        assertEquals(templates + templates.first(), recommendations)
        assertNull(schedule.recommended(thursday, thursday))
        assertNull(schedule.recommended(thursday, thursday.minusDays(1)))
        assertEquals(templates[1], schedule.recommended(thursday, thursday.plusDays(15)))
    }
}

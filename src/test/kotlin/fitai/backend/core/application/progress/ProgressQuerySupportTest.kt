package fitai.backend.core.application.progress

import fitai.backend.core.application.queries.progress.*
import fitai.backend.core.ports.progress.ProgressReadRepository
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

class ProgressQuerySupportTest {
    private val repository = Mockito.mock(ProgressReadRepository::class.java)
    private val clock = Clock.fixed(Instant.parse("2025-03-31T12:00:00Z"), ZoneOffset.UTC)
    private val support = ProgressQuerySupport(repository, clock, JsonMapper.builder().addModule(KotlinModule.Builder().build()).build())

    @Test
    fun `periods use UTC calendar boundaries and clamp missing dates`() {
        assertEquals(Instant.parse("2025-03-25T00:00:00Z").toEpochMilli(), support.range("user", "week")!!.fromMs)
        assertEquals(Instant.parse("2025-02-28T00:00:00Z").toEpochMilli(), support.range("user", "month")!!.fromMs)
        assertEquals(Instant.parse("2024-12-31T00:00:00Z").toEpochMilli(), support.range("user", "three_months")!!.fromMs)
        assertNull(support.range("user", "invalid"))
    }

    @Test
    fun `cursor retains interval and is bound to user endpoint and request`() {
        val from = Instant.parse("2025-03-24T00:00:00Z").toEpochMilli()
        val to = Instant.parse("2025-03-30T12:00:00Z").toEpochMilli()
        val cursor = ProgressCursor("exercises", support.userHash("user"), "week", from, to, 20, null,
            ExercisePageKey(to, UUID.randomUUID()), null)
        val encoded = support.encode(cursor)
        assertEquals(cursor, support.decode(encoded, "exercises", "user", "week", 20, null))
        assertNull(support.decode(encoded, "exercises", "other", "week", 20, null))
        assertNull(support.decode(encoded, "exercises", "user", "month", 20, null))
        assertNull(support.decode(encoded, "exercises", "user", "week", 21, null))
        assertNull(support.decode("bad cursor", "exercises", "user", "week", 20, null))
    }

    @Test
    fun `comparison needs two points and uses signed percentage`() {
        val id = UUID.randomUUID()
        val first = MetricPoint(id, UUID.randomUUID(), 1, BigDecimal("60"))
        val last = MetricPoint(id, UUID.randomUUID(), 2, BigDecimal("45"))
        assertNull(support.change(listOf(first)))
        assertEquals(ProgressChange(BigDecimal("-15"), BigDecimal("-25.00")), support.change(listOf(first, last)))
    }
}

package fitai.backend.shared.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

class DomainPrimitivesTest {
    private class SampleEntity(id: UUID) : Entity<UUID>(id)
    private class OtherEntity(id: UUID) : Entity<UUID>(id)
    private class SampleValue(private val text: String) : ValueObject() {
        override fun equalityComponents(): List<Any?> = listOf(text)
    }

    private class SampleEvent : DomainEvent()
    private class SampleAggregate(id: UUID) : AggregateRoot<UUID>(id) {
        fun change() = raise(SampleEvent())
    }

    @Test
    fun `entities compare by type and identity`() {
        val id = UUID.randomUUID()
        assertEquals(SampleEntity(id), SampleEntity(id))
        assertEquals(SampleEntity(id).hashCode(), SampleEntity(id).hashCode())
        assertNotEquals(SampleEntity(id), OtherEntity(id))
        assertNotEquals(SampleEntity(id), SampleEntity(UUID.randomUUID()))
    }

    @Test
    fun `value objects compare by components`() {
        assertEquals(SampleValue("kg"), SampleValue("kg"))
        assertNotEquals(SampleValue("kg"), SampleValue("lb"))
    }

    @Test
    fun `aggregate retains events until explicitly cleared`() {
        val aggregate = SampleAggregate(UUID.randomUUID())
        aggregate.change()

        val snapshot = aggregate.domainEvents
        assertEquals(1, snapshot.size)
        assertFalse(snapshot.single().occurredAt.isAfter(Instant.now()))
        assertEquals(1, aggregate.domainEvents.size)

        aggregate.clearDomainEvents()
        assertEquals(0, aggregate.domainEvents.size)
        assertEquals(1, snapshot.size)
    }

    @Test
    fun `result composes successes and retains expected failure`() {
        val error = DomainError("sample.invalid", "Invalid sample")
        val success: DomainResult<Int> = DomainResult.success(2)
        val failure: DomainResult<Int> = DomainResult.failure(error)

        assertEquals(6, success.map { it + 1 }.flatMap { DomainResult.success(it * 2) }.getOrThrow())
        assertEquals(DomainResult.Failure(error), failure.map { it + 1 })
        assertEquals(DomainResult.Failure(error), failure.flatMap { DomainResult.success(it + 1) })
        assertEquals("sample.invalid", failure.fold({ "unexpected" }, { it.code }))
        assertThrows(DomainInvariantException::class.java) { failure.getOrThrow() }
    }

    @Test
    fun `guards reject boundaries and accept valid values`() {
        assertEquals("value.required", Guard.notBlank("  ", "title")?.code)
        assertEquals("value.required", Guard.nonZero(UUID(0L, 0L), "id")?.code)
        assertEquals("value.out.of.range", Guard.inRange(11, 1, 10, "count")?.code)
        assertEquals(null, Guard.inRange(10, 1, 10, "count"))
        assertEquals(GeneralErrors.required("title"), Guard.first(null, Guard.notBlank("", "title")))
    }
}

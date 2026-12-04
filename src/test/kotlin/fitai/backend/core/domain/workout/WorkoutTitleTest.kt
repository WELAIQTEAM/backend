package fitai.backend.core.domain.workout

import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.getOrThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class WorkoutTitleTest {
    private val programId = UUID.randomUUID()
    private val date = LocalDate.of(2026, 12, 4)
    private val title = "я".repeat(14) + "💪"

    @Test fun `creation and renaming accept fifteen characters and reject sixteen`() {
        val workout = Workout.schedule(programId, "user", " $title ", date).getOrThrow()
        assertEquals(title, workout.title)
        val tooLong = title + "!"
        for (result in listOf(
            Workout.schedule(programId, "user", tooLong, date),
            Workout.startUnplanned(programId, "user", tooLong, Instant.EPOCH),
            workout.changeMetadata(tooLong, date, null),
        )) {
            val error = (result as DomainResult.Failure).error
            assertEquals("workout.title.invalid", error.code)
            assertEquals("Workout title is too long (maximum 15 characters)", error.message)
        }
        assertEquals(title, workout.title)
    }

    @Test fun `legacy title survives loading and metadata edits until renamed`() {
        val legacyTitle = "а".repeat(200)
        val workout = Workout.restore(
            programId, null, UUID.randomUUID(), "user", legacyTitle, date,
            null, null, null, emptyList(), emptyList(),
        ).getOrThrow()
        workout.changeMetadata(legacyTitle, date.plusDays(1), "notes").getOrThrow()
        assertEquals(legacyTitle, workout.title)
        workout.changeMetadata(title, date, null).getOrThrow()
        assertEquals(title, workout.title)
    }
}

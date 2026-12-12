package fitai.backend.core.domain.workout

import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.shared.domain.getOrThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

class WorkoutTitleTest {
    private val programId = UUID.randomUUID()
    private val title = "я".repeat(14) + "💪"

    @Test fun `template titles accept fifteen characters and reject sixteen`() {
        assertEquals(null, Workout.validateTitle(title))
        assertEquals("workout.title.invalid", Workout.validateTitle(title + "!")?.error?.code)
    }

    @Test fun `legacy title survives loading`() {
        val legacyTitle = "а".repeat(200)
        val workout = Workout.restore(
            programId, UUID.randomUUID(), "user", legacyTitle, Instant.EPOCH,
            null, null, emptyList(), emptyList(), templateId = UUID.randomUUID(),
        ).getOrThrow()
        assertEquals(legacyTitle, workout.title)
    }
}

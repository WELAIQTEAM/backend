package fitai.backend.core.domain.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.core.domain.model.workout.SetOutcome
import fitai.backend.core.domain.model.workout.SetValues
import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.core.domain.model.workout.events.WorkoutCompleted
import fitai.backend.core.domain.model.workout.events.WorkoutResultsChanged
import fitai.backend.shared.domain.getOrThrow
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID

class WorkoutProgressEventsTest {
    @Test
    fun `completion and subsequent correction emit events only on success`() {
        val start = Instant.parse("2025-01-01T10:00:00Z")
        val workout = Workout.startUnplanned(UUID.randomUUID(), "user", "Workout", start).getOrThrow()
        val executionId = workout.selectExercise(UUID.randomUUID()).getOrThrow()
        val setId = workout.recordSet(executionId, SetValues(SetOutcome.PERFORMED, reps = 10), MeasurementType.REPS).getOrThrow()
        assertTrue(workout.domainEvents.isEmpty())
        workout.finishWithSkips(start.plusSeconds(60), false, emptyList(), emptyList()).getOrThrow()
        assertTrue(workout.domainEvents.any { it is WorkoutCompleted })
        assertTrue(workout.domainEvents.any { it is fitai.backend.core.domain.model.workout.events.WorkoutStatusChanged })
        workout.clearDomainEvents()
        workout.updateSet(setId, SetValues(SetOutcome.PERFORMED, reps = 12), MeasurementType.REPS).getOrThrow()
        assertTrue(workout.domainEvents.single() is WorkoutResultsChanged)
        workout.clearDomainEvents()
        workout.updateSet(setId, SetValues(SetOutcome.PERFORMED, reps = -1), MeasurementType.REPS)
        assertTrue(workout.domainEvents.isEmpty())
    }
}

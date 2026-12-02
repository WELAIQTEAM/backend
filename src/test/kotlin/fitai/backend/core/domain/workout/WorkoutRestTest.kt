package fitai.backend.core.domain.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.core.domain.model.workout.*
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.getOrThrow
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class WorkoutRestTest {
    @Test fun `rest is independent for superset exercises and survives plan changes`() {
        val drafts = listOf(
            PlannedExerciseDraft(UUID.randomUUID(), MeasurementType.REPS, restSeconds = 90),
            PlannedExerciseDraft(UUID.randomUUID(), MeasurementType.REPS),
        )
        val workout = Workout.schedule(UUID.randomUUID(), "user", "Workout", LocalDate.of(2025, 1, 1), exercises = drafts).getOrThrow()
        val ids = workout.plannedExercises.map { it.id }
        workout.createSuperset(ids).getOrThrow()
        workout.changeExerciseRest(ids[0], 30).getOrThrow()
        assertEquals(listOf(30, 0), workout.workoutPlan.supersets.single().exercises.map { it.restSeconds })
        workout.reorderExercises(ids.reversed()).getOrThrow()
        workout.replacePlannedExercise(ids[0], UUID.randomUUID(), MeasurementType.REPS).getOrThrow()
        assertEquals(30, workout.plannedExercises.single { it.id == ids[0] }.restSeconds)
        workout.start(Instant.parse("2025-01-01T10:00:00Z")).getOrThrow()
        workout.changeExerciseRest(ids[0], Int.MAX_VALUE).getOrThrow()
        assertTrue(workout.changeExerciseRest(ids[0], -1) is DomainResult.Failure)
        assertEquals(Int.MAX_VALUE, workout.plannedExercises.single { it.id == ids[0] }.restSeconds)
        val preview = workout.completionPreview()
        workout.finishWithSkips(Instant.parse("2025-01-01T11:00:00Z"), true, preview.exercises, preview.sets.map { it.plannedSetId }).getOrThrow()
        assertTrue(workout.changeExerciseRest(ids[0], 0) is DomainResult.Failure)
    }

    @Test fun `rest can be set on an exercise added during a workout`() {
        val workout = Workout.startUnplanned(UUID.randomUUID(), "user", "Workout", Instant.parse("2025-01-01T10:00:00Z")).getOrThrow()
        val id = workout.addExercise(UUID.randomUUID()).getOrThrow()
        assertEquals(0, workout.plannedExercises.single().restSeconds)
        workout.changeExerciseRest(id, 45).getOrThrow()
        assertEquals(45, workout.plannedExercises.single().restSeconds)
        assertTrue(workout.changeExerciseRest(UUID.randomUUID(), 10) is DomainResult.Failure)
        assertTrue(Workout.schedule(UUID.randomUUID(), "user", "Workout", LocalDate.now(), exercises = listOf(PlannedExerciseDraft(UUID.randomUUID(), MeasurementType.REPS, restSeconds = -1))) is DomainResult.Failure)
    }
}

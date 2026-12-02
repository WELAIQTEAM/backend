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

class WorkoutRemovePlannedExerciseTest {
    private val start = Instant.parse("2025-01-01T10:00:00Z")
    private val exercise = UUID.randomUUID()

    private fun workout(count: Int = 1): Workout = Workout.schedule(UUID.randomUUID(), "user", "Workout", LocalDate.of(2025, 1, 1)).getOrThrow().also {
        it.replacePlan(List(count) { PlannedExerciseDraft(exercise, MeasurementType.REPS, sets = listOf(PlannedSetDraft(minReps = 10, maxReps = 10))) }).getOrThrow()
    }

    @Test
    fun `removes before start and maintains superset membership and positions`() {
        val workout = workout(4)
        val ids = workout.plannedExercises.map { it.id }
        val group = workout.createSuperset(ids.take(3)).getOrThrow()
        workout.removePlannedExercise(ids[1]).getOrThrow()
        assertEquals(listOf(ids[0], ids[2], ids[3]), workout.plannedExercises.map { it.id })
        assertEquals(listOf(0, 1, 2), workout.plannedExercises.map { it.position })
        assertEquals(group, workout.workoutPlan.supersets.single().id)
        workout.removePlannedExercise(ids[0]).getOrThrow()
        assertTrue(workout.workoutPlan.supersets.isEmpty())
        assertTrue(workout.removePlannedExercise(ids[0]) is DomainResult.Failure)
    }

    @Test
    fun `removes pending and skipped executions in active or finished workout`() {
        val active = workout()
        val id = active.plannedExercises.single().id
        active.start(start).getOrThrow()
        active.selectExercise(exercise, id).getOrThrow()
        active.removePlannedExercise(id).getOrThrow()
        assertTrue(active.exerciseExecutions.isEmpty())

        val finished = workout()
        val finishedId = finished.plannedExercises.single().id
        finished.start(start).getOrThrow()
        finished.skipExercise(finishedId).getOrThrow()
        finished.finishWithSkips(start.plusSeconds(60), false, emptyList(), emptyList()).getOrThrow()
        finished.removePlannedExercise(finishedId).getOrThrow()
        assertTrue(finished.exerciseExecutions.isEmpty())
        assertTrue(finished.plannedExercises.isEmpty())
    }

    @Test
    fun `performed set prevents removal in active and finished workout`() {
        val workout = workout()
        val planned = workout.plannedExercises.single()
        workout.start(start).getOrThrow()
        workout.recordPlannedExerciseSet(planned.id, null, SetValues(SetOutcome.PERFORMED, planned.sets.single().id, reps = 10), MeasurementType.REPS).getOrThrow()
        fun verify() {
            val result = workout.removePlannedExercise(planned.id) as DomainResult.Failure
            assertEquals("workout.planned_exercise.has_performed_sets", result.error.code)
            assertEquals(planned.id, workout.plannedExercises.single().id)
            assertEquals(1, workout.exerciseExecutions.single().sets.size)
        }
        verify()
        workout.finishWithSkips(start.plusSeconds(60), false, emptyList(), emptyList()).getOrThrow()
        verify()
    }

    @Test
    fun `skipped set does not prevent removal`() {
        val workout = workout()
        val planned = workout.plannedExercises.single()
        workout.start(start).getOrThrow()
        workout.recordPlannedExerciseSet(planned.id, null, SetValues(SetOutcome.SKIPPED, planned.sets.single().id), MeasurementType.REPS).getOrThrow()
        workout.removePlannedExercise(planned.id).getOrThrow()
        assertTrue(workout.plannedExercises.isEmpty())
        assertTrue(workout.exerciseExecutions.isEmpty())
    }
}

package fitai.backend.core.domain.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.core.domain.model.workout.*
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.getOrThrow
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.UUID

class WorkoutSupersetTest {
    private fun workout(vararg counts: Int, groups: List<IntRange> = listOf(0..1)): Workout {
        return startedWorkout(counts.map { count ->
            PlannedExerciseDraft(UUID.randomUUID(), MeasurementType.REPS, sets = List(count) { PlannedSetDraft(reps = 10) })
        }, groups = groups)
    }
    @Test fun `reordering preserves ids sets supersets and execution during workout`() {
        val workout = workout(2, 2, 2)
        val before = workout.plannedExercises.toList()
        val ids = before.map { it.id }
        val groupId = workout.workoutPlan.supersets.single().id
        val executionId = workout.selectExercise(before[0].exerciseId, ids[0], null).getOrThrow()
        workout.reorderExercises(listOf(ids[2], ids[0], ids[1])).getOrThrow()
        assertEquals(listOf(ids[2], ids[0], ids[1]), workout.plannedExercises.map { it.id })
        assertEquals(listOf(0, 1, 2), workout.plannedExercises.map { it.position })
        before.forEach { original ->
            val after = workout.plannedExercises.single { it.id == original.id }
            assertEquals(original.sets.map { it.id }, after.sets.map { it.id })
            assertEquals(original.exerciseId, after.exerciseId)
        }
        assertEquals(groupId, workout.workoutPlan.supersets.single().id)
        assertEquals(listOf(1, 2), workout.workoutPlan.supersets.single().exercises.map { it.position })
        assertEquals(executionId, workout.exerciseExecutions.single().id)
        assertEquals(ids[0], workout.exerciseExecutions.single().plannedExerciseId)
    }

    @Test fun `invalid exercise orders and split supersets do not mutate plan`() {
        val workout = workout(1, 1, 1)
        val ids = workout.plannedExercises.map { it.id }
        for (invalid in listOf(ids.drop(1), listOf(ids[0], ids[0], ids[2]), listOf(ids[0], ids[1], UUID.randomUUID()), listOf(ids[0], ids[2], ids[1]))) {
            assertTrue(workout.reorderExercises(invalid) is DomainResult.Failure)
            assertEquals(ids, workout.plannedExercises.map { it.id })
        }
    }

    @Test fun `reorder exercises inside multiple supersets during workout`() {
        val workout = workout(1, 1, 1, 1, 1, 1, groups = listOf(0..2, 3..4))
        val before = workout.plannedExercises.toList()
        val ids = before.map { it.id }
        val (firstGroup, secondGroup) = workout.workoutPlan.supersets.map { it.id }
        val reordered = listOf(ids[5], ids[4], ids[3], ids[2], ids[0], ids[1])
        workout.reorderExercises(reordered).getOrThrow()
        assertEquals(reordered, workout.plannedExercises.map { it.id })
        assertEquals(listOf(ids[2], ids[0], ids[1]), workout.workoutPlan.supersets.single { it.id == firstGroup }.exercises.map { it.id })
        assertEquals(listOf(ids[4], ids[3]), workout.workoutPlan.supersets.single { it.id == secondGroup }.exercises.map { it.id })
        val setId = workout.recordPlannedExerciseSet(ids[0], null, SetValues(SetOutcome.PERFORMED, before[0].sets[0].id, reps = 10), MeasurementType.REPS).getOrThrow()
        val activeOrder = listOf(ids[1], ids[2], ids[0], ids[3], ids[4], ids[5])
        workout.reorderExercises(activeOrder).getOrThrow()
        assertEquals(activeOrder, workout.plannedExercises.map { it.id })
        assertEquals(activeOrder.take(3), workout.workoutPlan.supersets.single { it.id == firstGroup }.exercises.map { it.id })
        assertEquals(setId, workout.exerciseExecutions.single().sets.single().id)
        assertEquals(before.associate { it.id to it.sets.map { set -> set.id } }, workout.plannedExercises.associate { it.id to it.sets.map { set -> set.id } })
        val restored = Workout.restore(
            workout.programId,
            workout.id, workout.userId, workout.title, workout.startedAt, workout.finishedAt,
            workout.notes, workout.plannedExercises, workout.exerciseExecutions,
            workout.workoutPlan.supersets.associate { it.id to it.exercises.map { exercise -> exercise.id } },
            templateId = workout.templateId,
        ).getOrThrow()
        assertEquals(activeOrder, restored.plannedExercises.map { it.id })
        assertEquals(activeOrder.take(3), restored.workoutPlan.supersets.single { it.id == firstGroup }.exercises.map { it.id })
        assertTrue(workout.reorderExercises(listOf(ids[1], ids[5], ids[2], ids[0], ids[3], ids[4])) is DomainResult.Failure)
        assertEquals(activeOrder, workout.plannedExercises.map { it.id })
    }
}

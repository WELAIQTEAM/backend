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

class WorkoutCompletionBehaviorTest {
    @Test
    fun `finish with no performed sets requires confirmation and skips planned exercises`() {
        val start = Instant.parse("2025-01-01T10:00:00Z")
        val workout = Workout.schedule(UUID.randomUUID(), "user", "Workout", LocalDate.of(2025, 1, 1)).getOrThrow()
        val exerciseId = UUID.randomUUID()
        workout.replacePlan(List(2) {
            PlannedExerciseDraft(exerciseId, MeasurementType.REPS, sets = listOf(PlannedSetDraft(minReps = 10, maxReps = 10)))
        }).getOrThrow()
        workout.start(start).getOrThrow()
        val ids = workout.plannedExercises.map { it.id }
        workout.selectExercise(exerciseId, ids.first()).getOrThrow()
        val preview = workout.completionPreview()
        assertEquals(ids, preview.exercises)
        assertTrue(workout.finishWithSkips(start.plusSeconds(60), false, emptyList(), emptyList()) is DomainResult.Failure)
        assertEquals(WorkoutStatus.IN_PROGRESS, workout.status)
        workout.finishWithSkips(start.plusSeconds(60), true, preview.exercises, emptyList()).getOrThrow()
        assertEquals(WorkoutStatus.FINISHED, workout.status)
        assertEquals(ids.toSet(), workout.exerciseExecutions.mapNotNull { it.plannedExerciseId }.toSet())
        assertTrue(workout.exerciseExecutions.all { it.outcome == ExerciseOutcome.SKIPPED && it.sets.isEmpty() })
    }

    @Test
    fun `finish empty unplanned workout without confirmation`() {
        val start = Instant.parse("2025-01-01T10:00:00Z")
        val workout = Workout.startUnplanned(UUID.randomUUID(), "user", "Workout", start).getOrThrow()
        workout.finishWithSkips(start.plusSeconds(60), false, emptyList(), emptyList()).getOrThrow()
        assertEquals(WorkoutStatus.FINISHED, workout.status)
        assertTrue(workout.exerciseExecutions.isEmpty())
    }

    @Test
    fun `finish when all planned exercises were already skipped`() {
        val start = Instant.parse("2025-01-01T10:00:00Z")
        val workout = Workout.schedule(UUID.randomUUID(), "user", "Workout", LocalDate.of(2025, 1, 1)).getOrThrow()
        workout.replacePlan(listOf(PlannedExerciseDraft(UUID.randomUUID(), MeasurementType.REPS))).getOrThrow()
        workout.start(start).getOrThrow()
        workout.skipExercise(workout.plannedExercises.single().id).getOrThrow()
        workout.finishWithSkips(start.plusSeconds(60), false, emptyList(), emptyList()).getOrThrow()
        assertEquals(WorkoutStatus.FINISHED, workout.status)
        assertEquals(ExerciseOutcome.SKIPPED, workout.exerciseExecutions.single().outcome)
    }

    @Test
    fun `completion confirms and skips unresolved sets of replacement and unperformed exercises`() {
        val start = Instant.parse("2025-01-01T10:00:00Z")
        val workout = Workout.schedule(UUID.randomUUID(), "user", "Workout", LocalDate.of(2025, 1, 1)).getOrThrow()
        val original = UUID.randomUUID()
        val replacement = UUID.randomUUID()
        workout.replacePlan(List(2) {
            PlannedExerciseDraft(original, MeasurementType.REPS, sets = List(2) { PlannedSetDraft(minReps = 10, maxReps = 10) })
        }).getOrThrow()
        val first = workout.plannedExercises[0]
        val second = workout.plannedExercises[1]
        workout.start(start).getOrThrow()
        val setId = workout.recordPlannedExerciseSet(first.id, replacement,
            SetValues(SetOutcome.PERFORMED, first.sets[0].id, reps = 10), MeasurementType.REPS).getOrThrow()
        val preview = workout.completionPreview()
        assertEquals(listOf(second.id), preview.exercises)
        assertEquals(listOf(first.sets[1].id), preview.sets.map { it.plannedSetId })
        assertTrue(workout.finishWithSkips(start.plusSeconds(60), false, emptyList(), emptyList()) is DomainResult.Failure)
        assertEquals(WorkoutStatus.IN_PROGRESS, workout.status)
        workout.finishWithSkips(start.plusSeconds(60), true, preview.exercises, preview.sets.map { it.plannedSetId }).getOrThrow()
        val performed = workout.exerciseExecutions.single { it.plannedExerciseId == first.id }
        assertEquals(replacement, performed.actualExerciseId)
        assertEquals(SetOutcome.PERFORMED, performed.sets.single { it.id == setId }.outcome)
        assertEquals(SetOutcome.SKIPPED, performed.sets.single { it.plannedSetId == first.sets[1].id }.outcome)
        assertEquals(ExerciseOutcome.SKIPPED, workout.exerciseExecutions.single { it.plannedExerciseId == second.id }.outcome)
    }

    @Test
    fun `completion rejects stale skips without mutation then records confirmed skips`() {
        val exerciseId = UUID.randomUUID()
        val start = Instant.parse("2025-01-01T10:00:00Z")
        val workout = Workout.schedule(UUID.randomUUID(), "user", "Workout", LocalDate.of(2025, 1, 1)).getOrThrow()
        workout.replacePlan(List(2) {
            PlannedExerciseDraft(exerciseId, MeasurementType.REPS, sets = List(2) { PlannedSetDraft(minReps = 10, maxReps = 10) })
        }).getOrThrow()
        workout.start(start).getOrThrow()
        val first = workout.plannedExercises[0]
        val second = workout.plannedExercises[1]
        val performedId = workout.recordPlannedExerciseSet(first.id, null,
            SetValues(SetOutcome.PERFORMED, first.sets[0].id, reps = 10), MeasurementType.REPS).getOrThrow()
        val emptyId = workout.selectExercise(exerciseId).getOrThrow()
        val preview = workout.completionPreview()
        assertEquals(listOf(second.id), preview.exercises)
        assertEquals(listOf(first.sets[1].id), preview.sets.map { it.plannedSetId })
        assertEquals(listOf(emptyId), preview.emptyAdded)

        assertTrue(workout.finishWithSkips(start.plusSeconds(60), true, emptyList(), emptyList()) is DomainResult.Failure)
        assertEquals(WorkoutStatus.IN_PROGRESS, workout.status)
        assertEquals(2, workout.exerciseExecutions.size)
        assertEquals(1, workout.exerciseExecutions.first { it.plannedExerciseId == first.id }.sets.size)

        workout.finishWithSkips(start.plusSeconds(60), true, preview.exercises, preview.sets.map { it.plannedSetId }).getOrThrow()
        assertEquals(WorkoutStatus.FINISHED, workout.status)
        assertTrue(workout.exerciseExecutions.none { it.id == emptyId })
        assertEquals(ExerciseOutcome.SKIPPED, workout.exerciseExecutions.single { it.plannedExerciseId == second.id }.outcome)
        val firstExecution = workout.exerciseExecutions.single { it.plannedExerciseId == first.id }
        assertEquals(listOf(SetOutcome.PERFORMED, SetOutcome.SKIPPED), firstExecution.sets.map { it.outcome })
        assertTrue(workout.updateSet(performedId, SetValues(SetOutcome.SKIPPED), MeasurementType.REPS) is DomainResult.Failure)
        assertEquals(SetOutcome.PERFORMED, workout.exerciseExecutions.first { it.id == firstExecution.id }.sets.first().outcome)
    }
}

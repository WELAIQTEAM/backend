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
    fun `completion rejects stale skips without mutation then records confirmed skips`() {
        val exerciseId = UUID.randomUUID()
        val start = Instant.parse("2025-01-01T10:00:00Z")
        val workout = Workout.schedule("user", "Workout", LocalDate.of(2025, 1, 1)).getOrThrow()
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

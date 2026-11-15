package fitai.backend.core.domain.model.workout

import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.DomainResult.Success
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import java.util.UUID

/** Execution state is owned and coordinated by the Workout aggregate. */
internal class WorkoutExecution {
    var exercises: PersistentList<ExerciseExecution> = persistentListOf()
        private set
    private var actual: PersistentList<ExerciseExecution>
        get() = exercises
        set(value) { exercises = value }

    fun replaceAll(value: PersistentList<ExerciseExecution>) { exercises = value }
    fun find(id: UUID): ExerciseExecution? = exercises.firstOrNull { it.id == id }
    fun replace(updated: ExerciseExecution) {
        exercises = exercises.replacingAt(exercises.indexOfFirst { it.id == updated.id }, updated)
    }
    fun nextPosition(): Int = (exercises.mapNotNull { it.position }.maxOrNull() ?: -1) + 1
    private fun findExecution(id: UUID) = find(id)
    private fun replaceExecution(updated: ExerciseExecution) = replace(updated)
    private fun nextExercisePosition() = nextPosition()
    private fun <T> fail(code: String, message: String): DomainResult<T> = DomainResult.failure("workout.$code", message)
    private fun <T> missing(name: String): DomainResult<T> = fail("$name.not_found", "$name does not belong to workout")

    fun selectExercise(
        actualExerciseId: UUID,
        plannedExerciseId: UUID? = null,
        notes: String? = null
    ): DomainResult<UUID> {
        if (plannedExerciseId != null) {
            if (actual.any { it.plannedExerciseId == plannedExerciseId }) {
                return fail("planned_exercise.resolved", "Planned exercise already has a result")
            }
        }
        val id = UUID.randomUUID()
        actual = actual.adding(
            ExerciseExecution(
                id,
                plannedExerciseId,
                actualExerciseId,
                ExerciseOutcome.PENDING,
                nextExercisePosition(),
                notes,
                emptyList()
            )
        )
        return Success(id)
    }

    fun changeSelectedExercise(executionId: UUID, actualExerciseId: UUID, notes: String?): DomainResult<Unit> {
        val execution = findExecution(executionId) ?: return missing("exercise_execution")
        if (execution.outcome != ExerciseOutcome.PENDING) {
            return fail(
                "selection.not_pending",
                "Only pending exercise can be changed"
            )
        }
        if (execution.sets.isNotEmpty()) {
            return fail("selection.has_sets", "Exercise already has set records")
        }
        replaceExecution(execution.copy(actualExerciseId = actualExerciseId, notes = notes))
        return Success(Unit)
    }

    fun updateExecutionNotes(executionId: UUID, notes: String?): DomainResult<Unit> {
        val execution = findExecution(executionId) ?: return missing("exercise_execution")
        replaceExecution(execution.copy(notes = notes))
        return Success(Unit)
    }

    fun cancelExerciseSelection(executionId: UUID): DomainResult<Unit> {
        val execution = findExecution(executionId) ?: return missing("exercise_execution")
        if (execution.outcome != ExerciseOutcome.PENDING) {
            return fail(
                "selection.not_pending",
                "Only pending exercise can be removed"
            )
        }
        if (execution.sets.any { it.outcome == SetOutcome.PERFORMED }) {
            return fail(
                "selection.has_performed_sets",
                "Exercise has performed sets"
            )
        }
        actual = actual.filterNot { it.id == executionId }.toPersistentList()
        return Success(Unit)
    }

    fun skipExercise(plannedExerciseId: UUID): DomainResult<UUID> {
        val execution = actual.firstOrNull { it.plannedExerciseId == plannedExerciseId }
        if (execution == null) {
            val id = UUID.randomUUID()
            actual = actual.adding(
                ExerciseExecution(
                    id,
                    plannedExerciseId,
                    null,
                    ExerciseOutcome.SKIPPED,
                    null,
                    null,
                    emptyList()
                )
            )
            return Success(id)
        }
        if (execution.outcome != ExerciseOutcome.PENDING) return fail(
            "exercise.resolved",
            "Exercise has already been resolved"
        )
        if (execution.sets.any { it.outcome == SetOutcome.PERFORMED }) return fail(
            "exercise.has_performed_sets",
            "Exercise has performed sets"
        )
        replaceExecution(
            execution.copy(
                actualExerciseId = null,
                outcome = ExerciseOutcome.SKIPPED,
                position = null,
                sets = emptyList()
            )
        )
        return Success(execution.id)
    }

    fun applyCompletion(preview: CompletionPreview) {
        actual = actual.filterNot { it.id in preview.emptyAdded }.toPersistentList()
        for (plannedId in preview.exercises) {
            val existing = actual.firstOrNull { it.plannedExerciseId == plannedId }
            if (existing == null) {
                actual = actual.adding(
                    ExerciseExecution(
                        UUID.randomUUID(),
                        plannedId,
                        null,
                        ExerciseOutcome.SKIPPED,
                        null,
                        null,
                        emptyList()
                    )
                )
            } else {
                replaceExecution(
                    existing.copy(
                        actualExerciseId = null,
                        outcome = ExerciseOutcome.SKIPPED,
                        position = null,
                        sets = emptyList()
                    )
                )
            }
        }
        for (missingSet in preview.sets) {
            val execution = findExecution(missingSet.exerciseExecutionId)!!
            val skipped = SetExecution(UUID.randomUUID(), missingSet.plannedSetId, SetOutcome.SKIPPED, null, null, null)
            replaceExecution(execution.copy(sets = execution.sets + skipped))
        }
    }
}

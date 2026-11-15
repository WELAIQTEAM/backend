package fitai.backend.core.domain.model.workout

import fitai.backend.shared.domain.DomainResult
import java.util.*

/** Computes and validates completion without changing the workout. */
internal object WorkoutCompletion {
    fun preview(plan: WorkoutPlan, actual: List<ExerciseExecution>): CompletionPreview {
        val pendingExercises = mutableListOf<UUID>()
        val pendingSets = mutableListOf<PendingSet>()
        for (planned in plan.exercises) {
            val execution = actual.firstOrNull { it.plannedExerciseId == planned.id }
            if (execution == null || execution.outcome == ExerciseOutcome.PENDING) {
                pendingExercises += planned.id
            } else if (execution.outcome == ExerciseOutcome.PERFORMED && execution.actualExerciseId == planned.exerciseId) {
                val resolved = execution.sets.mapNotNull { it.plannedSetId }.toSet()
                pendingSets += planned.sets.filterNot { it.id in resolved }.map { PendingSet(execution.id, it.id) }
            }
        }
        return CompletionPreview(
            pendingExercises,
            pendingSets,
            actual.filter { it.plannedExerciseId == null && it.outcome == ExerciseOutcome.PENDING }.map { it.id },
        )
    }

    fun validate(
        preview: CompletionPreview,
        actual: List<ExerciseExecution>,
        confirmSkips: Boolean,
        expectedExercises: List<UUID>,
        expectedSets: List<UUID>
    ): DomainResult<Unit> {
        val setIds = preview.sets.map { it.plannedSetId }
        if (preview.exercises.isNotEmpty() || setIds.isNotEmpty() || expectedExercises.isNotEmpty() || expectedSets.isNotEmpty()) {
            if (!confirmSkips || expectedExercises.size != preview.exercises.size ||
                expectedExercises.toSet() != preview.exercises.toSet() || expectedSets.size != setIds.size ||
                expectedSets.toSet() != setIds.toSet()
            ) {
                return DomainResult.failure(
                    "workout.completion.changed",
                    "Remaining skips changed; refresh completion preview"
                )
            }
        }
        if (actual.none { execution -> execution.sets.any { it.outcome == SetOutcome.PERFORMED } }) {
            return DomainResult.failure("workout.completion.empty", "Empty workout cannot be finished")
        }
        return DomainResult.Success(Unit)
    }
}

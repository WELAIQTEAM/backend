package fitai.backend.core.domain.model.workout

import fitai.backend.shared.domain.DomainResult
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.*

/** Immutable plan; all changes are installed through the workout aggregate root. */
class WorkoutPlan internal constructor(
    exercises: List<PlannedExercise>,
    supersets: List<PlannedSuperset> = emptyList()
) {
    val exercises: ImmutableList<PlannedExercise> = exercises.toImmutableList()
    val supersets: ImmutableList<PlannedSuperset> = supersets.toImmutableList()

    companion object {
        internal fun fromDrafts(drafts: List<PlannedExerciseDraft>): DomainResult<WorkoutPlan> {
            val exercises = mutableListOf<PlannedExercise>()
            for ((position, draft) in drafts.withIndex()) {
                val id = UUID.randomUUID()
                val sets = mutableListOf<PlannedSet>()
                for ((setPosition, target) in draft.sets.withIndex()) {
                    val targets = when (val result = PlannedSetTargets.create(target, draft.measurementType)) {
                        is DomainResult.Success -> result.value
                        is DomainResult.Failure -> return result
                    }
                    sets += PlannedSet(UUID.randomUUID(), id, setPosition, target.kind, targets)
                }
                exercises += PlannedExercise(id, draft.exerciseId, position, draft.notes, sets)
            }
            return DomainResult.Success(WorkoutPlan(exercises))
        }
    }

    internal fun appendExercise(exerciseId: UUID, notes: String?): Pair<WorkoutPlan, UUID> {
        val id = UUID.randomUUID()
        val position = (exercises.maxOfOrNull { it.position } ?: -1) + 1
        val exercise = PlannedExercise(id, exerciseId, position, notes, emptyList())
        return WorkoutPlan(exercises + exercise, supersets) to id
    }

    internal fun changeSuperset(id: UUID, exerciseIds: List<UUID>, creating: Boolean): DomainResult<WorkoutPlan> {
        if (creating && supersets.any { it.id == id } || !creating && supersets.none { it.id == id }) {
            return DomainResult.failure("workout.superset.missing", "Superset already exists or was not found")
        }
        if (exerciseIds.distinct().size != exerciseIds.size) return DomainResult.failure(
            "workout.superset.duplicate",
            "An exercise cannot appear twice in a superset"
        )
        val selected = exerciseIds.map { exerciseId ->
            exercises.firstOrNull { it.id == exerciseId }
                ?: return DomainResult.failure("workout.superset.exercise_missing", "Planned exercise was not found")
        }
        if (supersets.filter { it.id != id }.any { group -> group.exercises.any { it.id in exerciseIds } }) {
            return DomainResult.failure(
                "workout.superset.exercise_used",
                "Exercise already belongs to another superset"
            )
        }
        val sorted = selected.sortedBy { it.position }
        if (sorted.zipWithNext().any { (a, b) -> b.position != a.position + 1 }) {
            return DomainResult.failure(
                "workout.superset.not_adjacent",
                "Superset exercises must be adjacent in the plan"
            )
        }
        return when (val result = PlannedSuperset.create(id, sorted)) {
            is DomainResult.Failure -> result
            is DomainResult.Success -> DomainResult.Success(
                WorkoutPlan(
                    exercises,
                    supersets.filter { it.id != id } + result.value))
        }
    }

    internal fun removeSuperset(id: UUID): DomainResult<WorkoutPlan> {
        if (supersets.none { it.id == id }) return DomainResult.failure(
            "workout.superset.missing",
            "Superset was not found"
        )
        return DomainResult.Success(WorkoutPlan(exercises, supersets.filter { it.id != id }))
    }
}

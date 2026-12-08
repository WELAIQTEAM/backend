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
                if (draft.restSeconds < 0) return DomainResult.failure("workout.rest_seconds.invalid", "Rest seconds must be non-negative")
                val id = UUID.randomUUID()
                val sets = mutableListOf<PlannedSet>()
                for ((setPosition, target) in draft.sets.withIndex()) {
                    val targets = when (val result = PlannedSetTargets.create(target, draft.measurementType)) {
                        is DomainResult.Success -> result.value
                        is DomainResult.Failure -> return result
                    }
                    sets += PlannedSet(UUID.randomUUID(), id, setPosition, target.kind, targets)
                }
                exercises += PlannedExercise(id, draft.exerciseId, position, draft.notes, sets, draft.restSeconds, draft.templateExerciseId)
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

    internal fun replaceExercise(id: UUID, exerciseId: UUID): WorkoutPlan {
        val updated = exercises.map { source ->
            if (source.id == id) PlannedExercise(source.id, exerciseId, source.position, source.notes, source.sets, source.restSeconds, source.templateExerciseId)
            else source
        }
        val byId = updated.associateBy { it.id }
        val groups = supersets.map { group ->
            when (val result = PlannedSuperset.create(group.id, group.exercises.map { byId.getValue(it.id) })) {
                is DomainResult.Success -> result.value
                is DomainResult.Failure -> error("Invalid existing superset: ${result.error.message}")
            }
        }
        return WorkoutPlan(updated, groups)
    }

    internal fun changeRest(id: UUID, restSeconds: Int): WorkoutPlan {
        val updated = exercises.map { source ->
            if (source.id == id) PlannedExercise(source.id, source.exerciseId, source.position, source.notes, source.sets, restSeconds, source.templateExerciseId) else source
        }
        val byId = updated.associateBy { it.id }
        val groups = supersets.map { group ->
            (PlannedSuperset.create(group.id, group.exercises.map { byId.getValue(it.id) }) as DomainResult.Success).value
        }
        return WorkoutPlan(updated, groups)
    }

    internal fun removeExercise(id: UUID): DomainResult<WorkoutPlan> {
        if (exercises.none { it.id == id }) {
            return DomainResult.failure("workout.planned_exercise.not_found", "Planned exercise was not found")
        }
        val remaining = exercises.filterNot { it.id == id }.mapIndexed { position, source ->
            PlannedExercise(source.id, source.exerciseId, position, source.notes, source.sets, source.restSeconds, source.templateExerciseId)
        }
        val byId = remaining.associateBy { it.id }
        val groups = mutableListOf<PlannedSuperset>()
        for (group in supersets) {
            val members = group.exercises.mapNotNull { byId[it.id] }
            if (members.size >= 2) {
                when (val result = PlannedSuperset.create(group.id, members)) {
                    is DomainResult.Success -> groups += result.value
                    is DomainResult.Failure -> return result
                }
            }
        }
        return DomainResult.Success(WorkoutPlan(remaining, groups))
    }

    internal fun reorder(ids: List<UUID>): DomainResult<WorkoutPlan> {
        if (ids.size != exercises.size || ids.toSet().size != ids.size || ids.toSet() != exercises.map { it.id }.toSet()) {
            return DomainResult.failure("workout.exercise_order.invalid", "Exercise order must contain every planned exercise exactly once")
        }
        val byId = exercises.associateBy { it.id }
        val reordered = ids.mapIndexed { position, id ->
            val source = byId.getValue(id)
            PlannedExercise(source.id, source.exerciseId, position, source.notes, source.sets, source.restSeconds, source.templateExerciseId)
        }
        val positions = ids.withIndex().associate { it.value to it.index }
        for (group in supersets) {
            val indexes = group.exercises.map { positions.getValue(it.id) }.sorted()
            if (indexes.zipWithNext().any { (a, b) -> b != a + 1 }) {
                return DomainResult.failure("workout.exercise_order.superset", "Superset exercises must remain together")
            }
        }
        val newById = reordered.associateBy { it.id }
        val groups = supersets.map { group ->
            val members = group.exercises.map { newById.getValue(it.id) }.sortedBy { it.position }
            when (val result = PlannedSuperset.create(group.id, members)) {
                is DomainResult.Success -> result.value
                is DomainResult.Failure -> return result
            }
        }
        return DomainResult.Success(WorkoutPlan(reordered, groups))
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

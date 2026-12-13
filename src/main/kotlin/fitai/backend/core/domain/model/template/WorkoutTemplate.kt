package fitai.backend.core.domain.model.template

import fitai.backend.core.domain.model.workout.*
import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.shared.domain.*
import java.math.BigDecimal
import java.util.UUID

data class TemplateSet(val reps: Int? = null, val weightKg: BigDecimal? = null,
    val durationSec: Int? = null, val distanceM: BigDecimal? = null, val setKind: String = "working")

data class TemplateExercise(val exerciseId: UUID, val templateExerciseId: UUID = UUID.randomUUID(),
    val notes: String? = null, val restSeconds: Int = 0, val sets: List<TemplateSet> = emptyList(),
    val supersetId: UUID? = null)

data class StartExerciseReplacement(
    val templateExerciseId: UUID,
    val exerciseId: UUID,
    val useInFutureWorkouts: Boolean = false,
)

data class PreviousSetKey(val templateExerciseId: UUID, val exerciseId: UUID, val position: Int)

data class WorkoutTemplate(val id: UUID, val programId: UUID, val title: String, val exercises: List<TemplateExercise>) {
    fun withPreviousSets(performed: Map<PreviousSetKey, TemplateSet>): WorkoutTemplate =
        copy(exercises = exercises.map { exercise ->
            val sets = exercise.sets.mapIndexed { index, target ->
                val key = PreviousSetKey(exercise.templateExerciseId, exercise.exerciseId, index)
                performed[key]?.copy(setKind = target.setKind) ?: target
            }
            exercise.copy(sets = sets)
        })

    fun replaceRows(
        replacements: List<StartExerciseReplacement>,
        targets: (UUID) -> ReplacementTargets?,
    ): DomainResult<WorkoutTemplate> {
        val swaps = replacements.associateBy { it.templateExerciseId }
        if (swaps.size != replacements.size || !exercises.map { it.templateExerciseId }.containsAll(swaps.keys))
            return DomainResult.failure("workout.start.replacements.invalid", "Each replacement must identify a distinct template entry")
        val updated = exercises.map { entry ->
            val swap = swaps[entry.templateExerciseId] ?: return@map entry
            val replacement = targets(swap.exerciseId)
                ?: return DomainResult.failure("exercise.not_found", "Exercise was not found")
            val sets = entry.sets.mapIndexed { index, old ->
                val draft = PlannedSetDraft(
                    reps = old.reps, targetWeightKg = old.weightKg,
                    targetDurationSec = old.durationSec, targetDistanceM = old.distanceM,
                )
                when (val result = replacement.at(index, draft)) {
                    is DomainResult.Failure -> return result
                    is DomainResult.Success -> with(result.value) {
                        TemplateSet(reps, weightKg, durationSec, distanceM, old.setKind)
                    }
                }
            }
            entry.copy(exerciseId = swap.exerciseId, sets = sets)
        }
        return DomainResult.success(copy(exercises = updated))
    }

    fun customizeStart(
        exerciseOrder: List<UUID>?,
        dissolveSupersetIds: List<UUID>,
        detachTemplateExerciseIds: List<UUID>,
    ): DomainResult<WorkoutTemplate> {
        val entries = exercises.associateBy { it.templateExerciseId }
        if (exerciseOrder != null && (exerciseOrder.size != entries.size || exerciseOrder.toSet() != entries.keys))
            return DomainResult.failure("workout.exercise_order.invalid", "Provide each template entry exactly once")

        val dissolved = dissolveSupersetIds.toSet()
        if (dissolved.size != dissolveSupersetIds.size || !exercises.mapNotNull { it.supersetId }.containsAll(dissolved))
            return DomainResult.failure("workout.start.supersets.invalid", "Provide distinct superset IDs from the template")

        val detached = detachTemplateExerciseIds.toSet()
        if (detached.size != detachTemplateExerciseIds.size || detached.any { entries[it]?.supersetId == null })
            return DomainResult.failure("workout.start.detach.invalid", "Provide distinct template entries belonging to supersets")
        val remainingMembers = exercises.filterNot { it.templateExerciseId in detached }
            .mapNotNull { it.supersetId }.groupingBy { it }.eachCount()

        val ordered = exerciseOrder?.map(entries::getValue) ?: exercises
        return DomainResult.success(copy(exercises = ordered.map { entry ->
            entry.copy(
                supersetId = entry.supersetId?.takeIf { group ->
                    group !in dissolved && entry.templateExerciseId !in detached && remainingMembers.getValue(group) >= 2
                },
            )
        }))
    }

    fun plan(measurementType: (UUID) -> MeasurementType?): DomainResult<WorkoutPlan> {
        Workout.validateTitle(title)?.let { return it }
        if (exercises.distinctBy { it.templateExerciseId }.size != exercises.size)
            return DomainResult.failure("template.plan.invalid", "Exercise entries must have unique IDs")
        val drafts = mutableListOf<PlannedExerciseDraft>()
        for (exercise in exercises) {
            val type = measurementType(exercise.exerciseId)
                ?: return DomainResult.failure("exercise.not_found", "Exercise was not found")
            val sets = exercise.sets.map { target ->
                if (!fitsColumn(target.weightKg, 6) || !fitsColumn(target.distanceM, 8))
                    return DomainResult.failure("template.plan.invalid", "Weight or distance exceeds the supported precision")
                val kind = SetKind.entries.find { it.name.lowercase() == target.setKind }
                    ?: return DomainResult.failure("template.plan.invalid", "Unknown set kind")
                PlannedSetDraft(kind, target.reps, target.weightKg, target.durationSec, target.distanceM)
            }
            drafts += PlannedExerciseDraft(exercise.exerciseId, type, exercise.notes, sets, exercise.restSeconds, exercise.templateExerciseId)
        }
        return WorkoutPlan.fromDrafts(drafts).flatMap { initial ->
            var plan = initial
            val groups = exercises.zip(plan.exercises).groupBy { it.first.supersetId }
            for ((group, members) in groups) {
                if (group == null) continue
                when (val result = plan.addSuperset(UUID.randomUUID(), members.map { it.second.id })) {
                    is DomainResult.Failure -> return result
                    is DomainResult.Success -> plan = result.value
                }
            }
            DomainResult.success(plan)
        }
    }

    private fun fitsColumn(value: BigDecimal?, integerDigits: Int): Boolean {
        if (value == null) return true
        val number = value.stripTrailingZeros()
        return number.scale() <= 2 && number.precision().toLong() - number.scale() <= integerDigits
    }
}

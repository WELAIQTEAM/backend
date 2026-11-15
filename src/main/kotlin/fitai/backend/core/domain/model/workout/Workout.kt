package fitai.backend.core.domain.model.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.shared.domain.AggregateRoot
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.DomainResult.Success
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.*

/** All plan and execution changes go through this root. Catalog existence is checked by the caller. */
class Workout private constructor(
    id: UUID,
    val userId: String,
    title: String,
    scheduledDate: LocalDate?,
    startedAt: Instant?,
) : AggregateRoot<UUID>(id) {
    var title: String = title
        private set
    var scheduledDate: LocalDate? = scheduledDate
        private set
    var startedAt: Instant? = startedAt
        private set
    var finishedAt: Instant? = null
        private set
    var notes: String? = null
        private set

    private var plan = WorkoutPlan(emptyList())
    val workoutPlan: WorkoutPlan get() = plan
    private var actual: PersistentList<ExerciseExecution> = persistentListOf()

    val plannedExercises: ImmutableList<PlannedExercise> get() = plan.exercises
    val exerciseExecutions: ImmutableList<ExerciseExecution> get() = actual
    val status: WorkoutStatus
        get() = when {
            finishedAt != null -> WorkoutStatus.FINISHED
            startedAt != null -> WorkoutStatus.IN_PROGRESS
            else -> WorkoutStatus.SCHEDULED
        }

    fun canDelete(): Boolean {
        return startedAt == null ||
                (plan.exercises.isEmpty() && finishedAt == null && actual.none { execution ->
                    execution.sets.any { it.outcome == SetOutcome.PERFORMED }
                })
    }

    fun changeMetadata(title: String, scheduledDate: LocalDate, notes: String?): DomainResult<Unit> {
        if (startedAt != null) return fail("plan.frozen", "Plan is frozen after workout start")

        val normalized = title.trim()
        if (normalized.length !in 1..200) {
            return fail("title.invalid", "Workout title must contain 1 to 200 characters")
        }

        this.title = normalized
        this.scheduledDate = scheduledDate
        this.notes = notes

        return Success(Unit)
    }

    fun replacePlan(exercises: List<PlannedExerciseDraft>): DomainResult<Unit> {
        if (startedAt != null) {
            return fail("plan.frozen", "Plan is frozen after workout start")
        }

        return when (val result = WorkoutPlan.fromDrafts(exercises)) {
            is DomainResult.Failure -> result
            is Success -> {
                plan = result.value; Success(Unit)
            }
        }
    }

    fun reorderExercises(ids: List<UUID>): DomainResult<Unit> {
        if (finishedAt != null) return fail("exercise_order.finished", "Cannot reorder exercises in a finished workout")
        return when (val result = plan.reorder(ids)) {
            is DomainResult.Failure -> result
            is Success -> { plan = result.value; Success(Unit) }
        }
    }

    fun createSuperset(exerciseIds: List<UUID>): DomainResult<UUID> {
        if (startedAt != null) {
            return fail("plan.frozen", "Plan is frozen after workout start")
        }
        val id = UUID.randomUUID()
        return when (val result = plan.changeSuperset(id, exerciseIds, true)) {
            is DomainResult.Failure -> result
            is Success -> {
                plan = result.value; Success(id)
            }
        }
    }

    fun updateSuperset(id: UUID, exerciseIds: List<UUID>): DomainResult<Unit> {
        if (startedAt != null) {
            return fail("plan.frozen", "Plan is frozen after workout start")
        }
        return when (val result = plan.changeSuperset(id, exerciseIds, false)) {
            is DomainResult.Failure -> result
            is Success -> {
                plan = result.value; Success(Unit)
            }
        }
    }

    fun removeSuperset(id: UUID): DomainResult<Unit> {
        if (startedAt != null) {
            return fail("plan.frozen", "Plan is frozen after workout start")
        }
        return when (val result = plan.removeSuperset(id)) {
            is DomainResult.Failure -> result
            is Success -> {
                plan = result.value; Success(Unit)
            }
        }
    }

    fun start(at: Instant): DomainResult<Unit> {
        if (startedAt != null) {
            return fail("already.started", "Workout has already started")
        }
        val normalized = normalize(at) ?: return fail("time.invalid", "Time is outside supported range")
        startedAt = normalized
        return Success(Unit)
    }

    fun addExercise(exerciseId: UUID, notes: String? = null): DomainResult<UUID> {
        if (status != WorkoutStatus.IN_PROGRESS) return notRunning()
        val (updated, id) = plan.appendExercise(exerciseId, notes)
        plan = updated
        return Success(id)
    }

    fun recordPlannedExerciseSet(
        plannedExerciseId: UUID,
        actualExerciseId: UUID?,
        values: SetValues,
        measurementType: MeasurementType,
    ): DomainResult<UUID> {
        if (status != WorkoutStatus.IN_PROGRESS) return notRunning()
        val planned = findPlan(plannedExerciseId) ?: return missing("planned_exercise")
        val existing = actual.firstOrNull { it.plannedExerciseId == plannedExerciseId }
        if (existing?.outcome == ExerciseOutcome.SKIPPED) return fail("exercise.skipped", "Exercise is skipped")
        if (existing != null && actualExerciseId != null && actualExerciseId != existing.actualExerciseId) {
            return fail("exercise.actual_mismatch", "Selected exercise differs from existing execution")
        }
        val execution = existing ?: ExerciseExecution(
            UUID.randomUUID(), plannedExerciseId, actualExerciseId ?: planned.exerciseId,
            ExerciseOutcome.PENDING, nextExercisePosition(), null, emptyList(),
        )
        val result = buildSet(execution, values, UUID.randomUUID(), null, measurementType)
        if (result is DomainResult.Failure) return result
        val set = (result as Success).value
        val updated = execution.copy(
            outcome = if (set.outcome == SetOutcome.PERFORMED) ExerciseOutcome.PERFORMED else execution.outcome,
            sets = execution.sets + set,
        )
        if (existing == null) actual = actual.adding(updated) else replaceExecution(updated)
        return Success(set.id)
    }

    fun selectExercise(
        actualExerciseId: UUID,
        plannedExerciseId: UUID? = null,
        notes: String? = null
    ): DomainResult<UUID> {
        if (status != WorkoutStatus.IN_PROGRESS) {
            return notRunning()
        }
        if (plannedExerciseId != null) {
            if (findPlan(plannedExerciseId) == null) {
                return missing("planned_exercise")
            }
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
        if (status != WorkoutStatus.IN_PROGRESS) {
            return notRunning()
        }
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
        if (startedAt == null) {
            return fail("not.started", "Workout has not started")
        }
        val execution = findExecution(executionId) ?: return missing("exercise_execution")
        replaceExecution(execution.copy(notes = notes))
        return Success(Unit)
    }

    fun cancelExerciseSelection(executionId: UUID): DomainResult<Unit> {
        if (status != WorkoutStatus.IN_PROGRESS) {
            return notRunning()
        }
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
        if (status != WorkoutStatus.IN_PROGRESS) {
            return notRunning()
        }
        if (findPlan(plannedExerciseId) == null) {
            return missing("planned_exercise")
        }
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

    fun recordSet(executionId: UUID, values: SetValues, measurementType: MeasurementType): DomainResult<UUID> {
        if (status != WorkoutStatus.IN_PROGRESS) {
            return notRunning()
        }
        val execution = findExecution(executionId) ?: return missing("exercise_execution")
        if (execution.outcome == ExerciseOutcome.SKIPPED) {
            return fail("exercise.skipped", "Exercise is skipped")
        }
        val result = buildSet(execution, values, UUID.randomUUID(), null, measurementType)
        if (result is DomainResult.Failure) {
            return result
        }
        val set = (result as Success).value
        replaceExecution(
            execution.copy(
                outcome = if (set.outcome == SetOutcome.PERFORMED) ExerciseOutcome.PERFORMED else execution.outcome,
                sets = execution.sets + set,
            )
        )
        return Success(set.id)
    }

    fun updateSet(setId: UUID, values: SetValues, measurementType: MeasurementType): DomainResult<Unit> {
        if (startedAt == null) {
            return fail("not.started", "Workout has not started")
        }
        val execution =
            actual.firstOrNull { parent -> parent.sets.any { it.id == setId } } ?: return missing("set_execution")
        val current = execution.sets.first { it.id == setId }
        val othersPerformed = execution.sets.any { it.id != setId && it.outcome == SetOutcome.PERFORMED }
        if (finishedAt != null && current.outcome == SetOutcome.PERFORMED &&
            values.outcome == SetOutcome.SKIPPED && !othersPerformed
        ) {
            return fail("finished.last_set", "Finished exercise needs a performed set")
        }
        val result = buildSet(
            execution,
            values.copy(plannedSetId = current.plannedSetId),
            setId,
            current.position,
            measurementType,
        )
        if (result is DomainResult.Failure) {
            return result
        }
        val updated = (result as Success).value
        val newOutcome = when {
            updated.outcome == SetOutcome.PERFORMED -> ExerciseOutcome.PERFORMED
            !othersPerformed && finishedAt == null -> ExerciseOutcome.PENDING
            else -> execution.outcome
        }
        replaceExecution(
            execution.copy(
                outcome = newOutcome,
                sets = execution.sets.map { if (it.id == setId) updated else it })
        )
        return Success(Unit)
    }

    fun deleteSet(setId: UUID): DomainResult<Unit> {
        if (status != WorkoutStatus.IN_PROGRESS) {
            return notRunning()
        }
        val execution =
            actual.firstOrNull { parent -> parent.sets.any { it.id == setId } } ?: return missing("set_execution")
        val remaining = execution.sets.filterNot { it.id == setId }
        replaceExecution(
            execution.copy(
                outcome = if (remaining.any { it.outcome == SetOutcome.PERFORMED }) ExerciseOutcome.PERFORMED else ExerciseOutcome.PENDING,
                sets = remaining,
            )
        )
        return Success(Unit)
    }

    fun completionPreview(): CompletionPreview {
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

    fun finishWithSkips(
        at: Instant,
        confirmSkips: Boolean,
        expectedExercises: List<UUID>,
        expectedSets: List<UUID>,
    ): DomainResult<Unit> {
        if (status != WorkoutStatus.IN_PROGRESS) {
            return notRunning()
        }
        val preview = completionPreview()
        val setIds = preview.sets.map { it.plannedSetId }
        if (preview.exercises.isNotEmpty() || setIds.isNotEmpty() || expectedExercises.isNotEmpty() || expectedSets.isNotEmpty()) {
            if (!confirmSkips || expectedExercises.size != preview.exercises.size ||
                expectedExercises.toSet() != preview.exercises.toSet() || expectedSets.size != setIds.size ||
                expectedSets.toSet() != setIds.toSet()
            ) {
                return fail("completion.changed", "Remaining skips changed; refresh completion preview")
            }
        }
        if (actual.none { execution -> execution.sets.any { it.outcome == SetOutcome.PERFORMED } }) {
            return fail("completion.empty", "Empty workout cannot be finished")
        }
        val finished = normalize(at) ?: return fail("time.invalid", "Time is outside supported range")
        if (finished < startedAt) return fail("time.before_start", "Finish time must follow start time")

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
        finishedAt = finished
        return Success(Unit)
    }

    fun correctFinishTime(at: Instant): DomainResult<Unit> {
        if (finishedAt == null) {
            return fail("not.finished", "Workout is not finished")
        }
        val corrected = normalize(at) ?: return fail("time.invalid", "Time is outside supported range")
        if (corrected < startedAt) {
            return fail("time.before_start", "Finish time must follow start time")
        }

        finishedAt = corrected
        return Success(Unit)
    }

    fun correctSkippedExercise(
        executionId: UUID,
        actualExerciseId: UUID,
        values: List<SetValues>,
        notes: String?,
        measurementType: MeasurementType,
    ): DomainResult<Unit> {
        if (finishedAt == null) {
            return fail("not.finished", "Workout is not finished")
        }
        val execution = findExecution(executionId) ?: return missing("exercise_execution")
        if (execution.outcome != ExerciseOutcome.SKIPPED || execution.plannedExerciseId == null) {
            return fail("correction.not_skipped", "Only a skipped planned exercise can be corrected")
        }
        if (values.isEmpty() || values.none { it.outcome == SetOutcome.PERFORMED }) {
            return fail("correction.no_performed_set", "Corrected exercise needs a performed set")
        }
        val planned = findPlan(execution.plannedExerciseId)!!
        if (actualExerciseId == planned.exerciseId) {
            val supplied = values.map { it.plannedSetId }
            if (supplied.size != supplied.toSet().size || supplied.toSet() != planned.sets.map { it.id }.toSet()) {
                return fail("correction.incomplete_plan", "Every original planned set needs one result")
            }
        } else if (values.any { it.plannedSetId != null }) {
            return fail("set.replacement_plan", "Replacement sets cannot reference original plan")
        }

        val corrected = execution.copy(
            actualExerciseId = actualExerciseId, outcome = ExerciseOutcome.PERFORMED,
            position = nextExercisePosition(), notes = notes
        )
        val results = mutableListOf<SetExecution>()
        var position = nextSetPosition(corrected)

        for (value in values) {
            val result = buildSet(corrected.copy(sets = results), value, UUID.randomUUID(), position, measurementType)
            if (result is DomainResult.Failure) return result

            val set = (result as Success).value
            results += set
            if (set.outcome == SetOutcome.PERFORMED) position++
        }
        replaceExecution(corrected.copy(sets = results.toList()))
        return Success(Unit)
    }

    private fun buildSet(
        execution: ExerciseExecution,
        values: SetValues,
        id: UUID,
        existingPosition: Int?,
        measurementType: MeasurementType,
    ): DomainResult<SetExecution> {
        if (values.startedAt != null && values.finishedAt != null && values.finishedAt < values.startedAt) {
            return fail("set.time.before_start", "Set finish time must not be before start time")
        }
        if (values.plannedSetId != null) {
            val planned = findPlan(execution.plannedExerciseId)
            if (planned == null || planned.sets.none { it.id == values.plannedSetId }) {
                return fail("set.wrong_plan", "Set does not belong to selected planned exercise")
            }
            if (planned.exerciseId != execution.actualExerciseId) {
                return fail("set.replacement_plan", "Replacement sets cannot reference original plan")
            }
            if (actual.any { parent -> parent.sets.any { it.plannedSetId == values.plannedSetId && it.id != id } }) {
                return fail("set.already_resolved", "Planned set already has a result")
            }
        }
        val actualValues = if (values.outcome == SetOutcome.SKIPPED) {
            if (values.plannedSetId == null || values.reps != null || values.weightKg != null ||
                values.durationSec != null || values.distanceM != null
            ) {
                return fail("set.skip.invalid", "Skipped set needs a plan and no actual values")
            }
            null
        } else {
            when (val result = PerformedSetValues.create(values, measurementType)) {
                is Success -> result.value
                is DomainResult.Failure -> return result
            }
        }
        return Success(
            SetExecution(
                id = id,
                plannedSetId = values.plannedSetId,
                outcome = values.outcome,
                position = if (values.outcome == SetOutcome.PERFORMED) existingPosition
                    ?: nextSetPosition(execution) else null,
                kind = if (values.outcome == SetOutcome.PERFORMED) values.kind else null,
                actualValues = actualValues,
                startedAt = values.startedAt,
                finishedAt = values.finishedAt,
            )
        )
    }

    private fun findPlan(id: UUID?): PlannedExercise? = plan.exercises.firstOrNull { it.id == id }
    private fun findExecution(id: UUID): ExerciseExecution? = actual.firstOrNull { it.id == id }
    private fun replaceExecution(updated: ExerciseExecution) {
        actual = actual.replacingAt(actual.indexOfFirst { it.id == updated.id }, updated)
    }

    private fun nextExercisePosition(): Int = (actual.mapNotNull { it.position }.maxOrNull() ?: -1) + 1
    private fun nextSetPosition(execution: ExerciseExecution): Int =
        (execution.sets.mapNotNull { it.position }.maxOrNull() ?: -1) + 1

    companion object {
        /** Reconstitutes one persisted aggregate. A corrupt graph is rejected before it can be changed. */
        internal fun restore(
            id: UUID,
            userId: String,
            title: String,
            scheduledDate: LocalDate?,
            startedAt: Instant?,
            finishedAt: Instant?,
            notes: String?,
            plannedExercises: List<PlannedExercise>,
            exerciseExecutions: List<ExerciseExecution>,
            supersets: Map<UUID, List<UUID>> = emptyMap(),
        ): DomainResult<Workout> {
            val created = create(id, userId, title, scheduledDate, startedAt)
            if (created is DomainResult.Failure) return created
            val workout = (created as Success).value
            val finish = finishedAt?.let(::normalize)
            if (finishedAt != null && (finish == null || workout.startedAt == null || finish < workout.startedAt)) {
                return fail("time.before_start", "Invalid stored finish time")
            }
            if (plannedExercises.map { it.id }.toSet().size != plannedExercises.size ||
                plannedExercises.map { it.position }.toSet().size != plannedExercises.size ||
                plannedExercises.any { it.position < 0 } ||
                exerciseExecutions.map { it.id }.toSet().size != exerciseExecutions.size
            ) return fail("stored_graph.invalid", "Invalid stored workout graph")
            val planIds = plannedExercises.map { it.id }.toSet()
            val allPlannedSets = plannedExercises.flatMap { it.sets }
            val setIds = allPlannedSets.map { it.id }.toSet()
            if (setIds.size != allPlannedSets.size || plannedExercises.any { exercise ->
                    exercise.sets.any { it.plannedExerciseId != exercise.id || it.position < 0 } ||
                            exercise.sets.map { it.position }.toSet().size != exercise.sets.size
                }) return fail("stored_graph.invalid", "Invalid stored workout graph")
            val linkedPlans = exerciseExecutions.mapNotNull { it.plannedExerciseId }
            if (linkedPlans.size != linkedPlans.toSet().size || linkedPlans.any { it !in planIds } ||
                exerciseExecutions.any { execution ->
                    execution.outcome == ExerciseOutcome.SKIPPED &&
                            (execution.plannedExerciseId == null || execution.actualExerciseId != null ||
                                    execution.position != null || execution.sets.isNotEmpty()) ||
                            execution.outcome != ExerciseOutcome.SKIPPED &&
                            (execution.actualExerciseId == null || execution.position == null || execution.position < 0)
                }
            ) return fail("stored_graph.invalid", "Invalid stored workout graph")
            val allResults = exerciseExecutions.flatMap { it.sets }
            val linkedSets = allResults.mapNotNull { it.plannedSetId }
            if (allResults.map { it.id }.toSet().size != allResults.size ||
                linkedSets.size != linkedSets.toSet().size ||
                exerciseExecutions.any { execution ->
                    execution.sets.any { set ->
                        set.plannedSetId != null && (
                                set.plannedSetId !in setIds ||
                                        allPlannedSets.first { it.id == set.plannedSetId }.plannedExerciseId != execution.plannedExerciseId
                                ) ||
                                set.outcome == SetOutcome.SKIPPED &&
                                (set.plannedSetId == null || set.position != null || set.kind != null || set.actualValues != null) ||
                                set.outcome == SetOutcome.PERFORMED &&
                                (set.position == null || set.position < 0 || set.kind == null || set.actualValues == null)
                    } || execution.sets.mapNotNull { it.position }.toSet().size !=
                            execution.sets.mapNotNull { it.position }.size
                }
            ) return fail("stored_graph.invalid", "Invalid stored workout graph")
            workout.notes = notes
            workout.finishedAt = finish
            var restoredPlan = WorkoutPlan(plannedExercises.sortedBy { it.position })
            for ((supersetId, exerciseIds) in supersets) {
                when (val result = restoredPlan.changeSuperset(supersetId, exerciseIds, true)) {
                    is DomainResult.Failure -> return fail("stored_graph.invalid", "Invalid stored superset")
                    is Success -> restoredPlan = result.value
                }
            }
            workout.plan = restoredPlan
            workout.actual = exerciseExecutions.sortedWith(compareBy(nullsLast()) { it.position }).toPersistentList()
            return Success(workout)
        }

        fun schedule(
            userId: String,
            title: String,
            scheduledDate: LocalDate,
            id: UUID = UUID.randomUUID()
        ): DomainResult<Workout> =
            create(id, userId, title, scheduledDate, null)

        fun startUnplanned(
            userId: String,
            title: String,
            at: Instant,
            id: UUID = UUID.randomUUID()
        ): DomainResult<Workout> =
            create(id, userId, title, null, at)

        private fun create(
            id: UUID,
            userId: String,
            title: String,
            date: LocalDate?,
            at: Instant?
        ): DomainResult<Workout> {
            if (userId.isBlank()) return fail("user_id.required", "User ID is required")
            val normalizedTitle = title.trim()
            if (normalizedTitle.length !in 1..200) return fail(
                "title.invalid",
                "Workout title must contain 1 to 200 characters"
            )
            val start = at?.let(::normalize)
            if (at != null && start == null) return fail("time.invalid", "Time is outside supported range")
            if (date == null && start == null) return fail(
                "date_or_start.required",
                "Workout needs a scheduled date or a start time"
            )
            return Success(Workout(id, userId, normalizedTitle, date, start))
        }

        private fun normalize(at: Instant): Instant? =
            at.takeIf { !it.isBefore(Instant.EPOCH) }?.truncatedTo(ChronoUnit.MILLIS)

        private fun error(code: String, message: String) = DomainError("workout.$code", message)
        private fun <T> fail(code: String, message: String): DomainResult<T> =
            DomainResult.Failure(error(code, message))

        private fun <T> missing(name: String): DomainResult<T> =
            fail("$name.not_found", "$name does not belong to workout")

        private fun <T> notRunning(): DomainResult<T> = fail("not_running", "Workout is not in progress")
    }
}

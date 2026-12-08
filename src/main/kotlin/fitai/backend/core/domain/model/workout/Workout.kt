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
import fitai.backend.core.domain.model.workout.events.WorkoutStatusChanged
import fitai.backend.core.domain.model.workout.events.WorkoutCompleted
import fitai.backend.core.domain.model.workout.events.WorkoutResultsChanged
import java.util.*

/** All plan and execution changes go through this root. Catalog existence is checked by the caller. */
class Workout private constructor(
    id: UUID,
    val userId: String,
    val programId: UUID,
    title: String,
    scheduledDate: LocalDate?,
    startedAt: Instant?,
) : AggregateRoot<UUID>(id) {
    var templateId: UUID? = null
        private set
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
    private val execution = WorkoutExecution()
    private var actual: PersistentList<ExerciseExecution>
        get() = execution.exercises
        set(value) { execution.replaceAll(value) }

    val plannedExercises: ImmutableList<PlannedExercise> get() = plan.exercises
    val exerciseExecutions: ImmutableList<ExerciseExecution> get() = actual
    var skippedAt: Instant? = null
        private set

    val status: WorkoutStatus
        get() = when {
            skippedAt != null -> WorkoutStatus.SKIPPED
            finishedAt != null -> WorkoutStatus.FINISHED
            startedAt != null -> WorkoutStatus.IN_PROGRESS
            else -> WorkoutStatus.SCHEDULED
        }

    fun canDelete(): Boolean {
        return status == WorkoutStatus.SCHEDULED
    }

    fun changeMetadata(title: String, scheduledDate: LocalDate, notes: String?): DomainResult<Unit> {
        if (startedAt != null) return fail("plan.frozen", "Plan is frozen after workout start")

        val normalized = title.trim()
        if (normalized != this.title) {
            validateTitle(normalized)?.let { return it }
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

    fun changeExerciseRest(plannedExerciseId: UUID, restSeconds: Int): DomainResult<Unit> {
        if (finishedAt != null) return fail("rest_seconds.finished", "Cannot change rest in a finished workout")
        if (restSeconds < 0) return fail("rest_seconds.invalid", "Rest seconds must be non-negative")
        if (findPlan(plannedExerciseId) == null) return missing("planned_exercise")
        plan = plan.changeRest(plannedExerciseId, restSeconds)
        return Success(Unit)
    }

    fun reorderExercises(ids: List<UUID>): DomainResult<Unit> {
        if (finishedAt != null) return fail("exercise_order.finished", "Cannot reorder exercises in a finished workout")
        return when (val result = plan.reorder(ids)) {
            is DomainResult.Failure -> result
            is Success -> { plan = result.value; Success(Unit) }
        }
    }

    fun removePlannedExercise(id: UUID): DomainResult<Unit> {
        if (findPlan(id) == null) return missing("planned_exercise")
        val linked = actual.filter { it.plannedExerciseId == id }
        if (linked.any { execution -> execution.sets.any { it.outcome == SetOutcome.PERFORMED } }) {
            return fail("planned_exercise.has_performed_sets", "Exercise has performed sets")
        }
        return when (val result = plan.removeExercise(id)) {
            is DomainResult.Failure -> result
            is Success -> {
                plan = result.value
                actual = actual.filterNot { it.plannedExerciseId == id }.toPersistentList()
                Success(Unit)
            }
        }
    }

    fun replacePlannedExercise(id: UUID, exerciseId: UUID, measurementType: MeasurementType): DomainResult<Unit> {
        if (finishedAt != null) return fail("planned_exercise.finished", "Cannot replace an exercise in a finished workout")
        val planned = findPlan(id) ?: return missing("planned_exercise")
        val linked = actual.firstOrNull { it.plannedExerciseId == id }
        if (linked != null && linked.sets.isNotEmpty()) {
            return fail("planned_exercise.has_sets", "Exercise has set records")
        }
        val incompatible = planned.sets.any { set ->
            val targets = set.targets
            PlannedSetTargets.create(
                PlannedSetDraft(set.kind, targets.minReps, targets.maxReps, targets.weightKg, targets.durationSec, targets.distanceM),
                measurementType,
            ) is DomainResult.Failure
        }
        if (incompatible) return fail("target.measurement_type", "Planned set targets do not match replacement exercise measurement type")
        plan = plan.replaceExercise(id, exerciseId)
        if (linked != null) {
            if (linked.outcome == ExerciseOutcome.SKIPPED) {
                actual = actual.filterNot { it.id == linked.id }.toPersistentList()
            } else {
                replaceExecution(linked.copy(actualExerciseId = exerciseId))
            }
        }
        return Success(Unit)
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
        if (skippedAt != null) return fail("not_running", "Skipped workout cannot start")
        startedAt = normalized
        raise(WorkoutStatusChanged(userId, programId, id, WorkoutStatus.SCHEDULED, WorkoutStatus.IN_PROGRESS, normalized))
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
        val updated = execution.withRecordedSet(set)
        if (existing == null) actual = actual.adding(updated) else replaceExecution(updated)
        return Success(set.id)
    }

    fun selectExercise(actualExerciseId: UUID, plannedExerciseId: UUID? = null, notes: String? = null): DomainResult<UUID> {
        if (status != WorkoutStatus.IN_PROGRESS) return notRunning()
        if (plannedExerciseId != null && findPlan(plannedExerciseId) == null) return missing("planned_exercise")
        return execution.selectExercise(actualExerciseId, plannedExerciseId, notes)
    }

    fun changeSelectedExercise(executionId: UUID, actualExerciseId: UUID, notes: String?): DomainResult<Unit> {
        if (status != WorkoutStatus.IN_PROGRESS) return notRunning()
        return execution.changeSelectedExercise(executionId, actualExerciseId, notes)
    }

    fun updateExecutionNotes(executionId: UUID, notes: String?): DomainResult<Unit> {
        if (startedAt == null) return fail("not.started", "Workout has not started")
        return execution.updateExecutionNotes(executionId, notes)
    }

    fun cancelExerciseSelection(executionId: UUID): DomainResult<Unit> {
        if (status != WorkoutStatus.IN_PROGRESS) return notRunning()
        return execution.cancelExerciseSelection(executionId)
    }

    fun skipExercise(plannedExerciseId: UUID): DomainResult<UUID> {
        if (status != WorkoutStatus.IN_PROGRESS) return notRunning()
        if (findPlan(plannedExerciseId) == null) return missing("planned_exercise")
        return execution.skipExercise(plannedExerciseId)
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
        replaceExecution(execution.withRecordedSet(set))
        return Success(set.id)
    }

    fun updateSet(setId: UUID, values: SetValues, measurementType: MeasurementType): DomainResult<Unit> {
        if (startedAt == null) {
            return fail("not.started", "Workout has not started")
        }
        val execution =
            actual.firstOrNull { parent -> parent.sets.any { it.id == setId } } ?: return missing("set_execution")
        val current = execution.sets.first { it.id == setId }
        val validation = execution.validateSetCorrection(current, values, finishedAt != null)
        if (validation is DomainResult.Failure) return validation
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
        replaceExecution(execution.withUpdatedSet(updated, finishedAt != null))
        if (finishedAt != null) raise(WorkoutResultsChanged(userId, id))
        return Success(Unit)
    }

    fun deleteSet(setId: UUID): DomainResult<Unit> {
        if (status != WorkoutStatus.IN_PROGRESS) {
            return notRunning()
        }
        val execution =
            actual.firstOrNull { parent -> parent.sets.any { it.id == setId } } ?: return missing("set_execution")
        replaceExecution(execution.withoutSet(setId))
        return Success(Unit)
    }

    fun completionPreview(): CompletionPreview = WorkoutCompletion.preview(plan, actual)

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
        val validation = WorkoutCompletion.validate(preview, confirmSkips, expectedExercises, expectedSets)
        if (validation is DomainResult.Failure) return validation
        val finished = normalize(at) ?: return fail("time.invalid", "Time is outside supported range")
        if (finished < startedAt) return fail("time.before_start", "Finish time must follow start time")

        execution.applyCompletion(preview)
        finishedAt = finished
        raise(WorkoutStatusChanged(userId, programId, id, WorkoutStatus.IN_PROGRESS, WorkoutStatus.FINISHED, finished))
        raise(WorkoutCompleted(userId, id))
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
        raise(WorkoutResultsChanged(userId, id))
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
        raise(WorkoutResultsChanged(userId, id))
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
    private fun findExecution(id: UUID): ExerciseExecution? = execution.find(id)
    private fun replaceExecution(updated: ExerciseExecution) = execution.replace(updated)

    private fun nextExercisePosition(): Int = execution.nextPosition()
    private fun nextSetPosition(execution: ExerciseExecution): Int =
        (execution.sets.mapNotNull { it.position }.maxOrNull() ?: -1) + 1

    companion object {
        const val MAX_TITLE_LENGTH = 15
        private const val LEGACY_TITLE_LIMIT = 200

        internal fun validateTitle(title: String, limit: Int = MAX_TITLE_LENGTH): DomainResult.Failure? {
            val message = when {
                title.isEmpty() -> "Workout title must not be blank"
                title.codePointCount(0, title.length) > limit -> "Workout title is too long (maximum $limit characters)"
                else -> return null
            }
            return DomainResult.Failure(error("title.invalid", message))
        }

        /** Reconstitutes one persisted aggregate. A corrupt graph is rejected before it can be changed. */
        internal fun restore(
            programId: UUID,
            skippedAt: Instant?,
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
            templateId: UUID? = null,
        ): DomainResult<Workout> {
            val created = create(id, programId, userId, title, scheduledDate, startedAt, titleLimit = LEGACY_TITLE_LIMIT)
            if (created is DomainResult.Failure) return created
            val workout = (created as Success).value
            workout.templateId = templateId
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
            workout.skippedAt = skippedAt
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

        fun startFromTemplate(userId: String, programId: UUID, templateId: UUID, title: String, plan: WorkoutPlan, at: Instant): Workout =
            Workout(UUID.randomUUID(), userId, programId, title, null, at.truncatedTo(ChronoUnit.MILLIS)).also {
                it.templateId = templateId
                it.plan = plan
            }

        fun schedule(
            programId: UUID,
            userId: String,
            title: String,
            scheduledDate: LocalDate,
            id: UUID = UUID.randomUUID(),
            exercises: List<PlannedExerciseDraft> = emptyList(),
        ): DomainResult<Workout> =
            create(id, programId, userId, title, scheduledDate, null, exercises)

        fun startUnplanned(
            programId: UUID,
            userId: String,
            title: String,
            at: Instant,
            id: UUID = UUID.randomUUID(),
            exercises: List<PlannedExerciseDraft> = emptyList(),
        ): DomainResult<Workout> =
            create(id, programId, userId, title, at.atZone(java.time.ZoneOffset.UTC).toLocalDate(), at, exercises)

        private fun create(
            id: UUID,
            programId: UUID,
            userId: String,
            title: String,
            date: LocalDate?,
            at: Instant?,
            exercises: List<PlannedExerciseDraft> = emptyList(),
            titleLimit: Int = MAX_TITLE_LENGTH,
        ): DomainResult<Workout> {
            if (userId.isBlank()) return fail("user_id.required", "User ID is required")
            val normalizedTitle = title.trim()
            validateTitle(normalizedTitle, titleLimit)?.let { return it }
            val start = at?.let(::normalize)
            if (at != null && start == null) return fail("time.invalid", "Time is outside supported range")
            if (date == null && start == null) return fail(
                "date_or_start.required",
                "Workout needs a scheduled date or a start time"
            )
            val plan = when (val result = WorkoutPlan.fromDrafts(exercises)) {
                is Success -> result.value
                is DomainResult.Failure -> return result
            }
            return Success(Workout(id, userId, programId, normalizedTitle, date, start).also { it.plan = plan })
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

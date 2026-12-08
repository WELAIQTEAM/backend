package fitai.backend.adapters.out.postgres.workout

import fitai.backend.core.application.queries.workout.ExerciseExecutionDetail
import fitai.backend.core.application.queries.workout.PlannedExerciseDetail
import fitai.backend.core.application.queries.workout.PlannedSetDetail
import fitai.backend.core.application.queries.workout.SetExecutionDetail
import fitai.backend.core.application.queries.workout.WorkoutDetail
import fitai.backend.core.application.queries.workout.WorkoutSummary
import fitai.backend.core.domain.model.workout.ExerciseExecution
import fitai.backend.core.domain.model.workout.ExerciseOutcome
import fitai.backend.core.domain.model.workout.PerformedSetValues
import fitai.backend.core.domain.model.workout.PlannedExercise
import fitai.backend.core.domain.model.workout.PlannedSet
import fitai.backend.core.domain.model.workout.PlannedSetTargets
import fitai.backend.core.domain.model.workout.SetExecution
import fitai.backend.core.domain.model.workout.SetKind
import fitai.backend.core.domain.model.workout.SetOutcome
import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.shared.domain.getOrThrow
import java.util.Locale

internal fun WorkoutJpaEntity.toSummary() = WorkoutSummary(
    id, title, scheduledDate, startedAt, finishedAt, notes, programId, skippedAt, templateId,
)

internal fun WorkoutJpaEntity.toDomain(): Workout = Workout.restore(
    programId, skippedAt,
    id, userId, title, scheduledDate, startedAt, finishedAt, notes,
    plannedExercises.sortedBy { it.position }.map { plan ->
        PlannedExercise(
            plan.id, plan.exerciseId, plan.position, plan.notes,
            plan.sets.sortedBy { it.position }.map { set ->
                PlannedSet(
                    set.id, plan.id, set.position, SetKind.valueOf(set.kind.uppercase(Locale.ROOT)),
                    PlannedSetTargets.restore(
                        set.minReps, set.maxReps, set.targetWeightKg,
                        set.targetDurationSec, set.targetDistanceM,
                    ).getOrThrow(),
                )
            },
            plan.restSeconds, plan.templateExerciseId,
        )
    },
    executions.sortedWith(compareBy(nullsLast()) { it.position }).map { execution ->
        ExerciseExecution(
            execution.id, execution.plannedExerciseId, execution.actualExerciseId,
            ExerciseOutcome.valueOf(execution.outcome.uppercase(Locale.ROOT)),
            execution.position, execution.notes,
            execution.sets.sortedWith(compareBy(nullsLast()) { it.position }).map { set ->
                val outcome = SetOutcome.valueOf(set.outcome.uppercase(Locale.ROOT))
                SetExecution(
                    set.id, set.plannedSetId, outcome, set.position,
                    set.kind?.let { SetKind.valueOf(it.uppercase(Locale.ROOT)) },
                    if (outcome == SetOutcome.PERFORMED) {
                        PerformedSetValues.restore(set.reps, set.weightKg, set.durationSec, set.distanceM).getOrThrow()
                    } else {
                        require(set.reps == null && set.weightKg == null &&
                            set.durationSec == null && set.distanceM == null)
                        null
                    },
                    set.startedAt, set.finishedAt,
                )
            },
        )
    },
    supersets.associate { group -> group.id to plannedExercises.filter { it.supersetId == group.id }.map { it.id } },
    templateId,
).getOrThrow()

internal fun WorkoutJpaEntity.toDetail() = WorkoutDetail(
    toSummary(),
    plannedExercises.sortedBy { it.position }.map { plan ->
        PlannedExerciseDetail(
            plan.id, plan.exerciseId, plan.position, plan.notes,
            plan.sets.sortedBy { it.position }.map { set ->
                PlannedSetDetail(
                    set.id, set.position, set.kind, set.minReps, set.maxReps,
                    set.targetWeightKg, set.targetDurationSec, set.targetDistanceM,
                )
            },
            plan.supersetId, plan.restSeconds,
        )
    },
    executions.sortedWith(compareBy(nullsLast()) { it.position }).map { execution ->
        ExerciseExecutionDetail(
            execution.id, execution.plannedExerciseId, execution.actualExerciseId,
            execution.outcome, execution.position, execution.notes,
            execution.sets.sortedWith(compareBy(nullsLast()) { it.position }).map { set ->
                SetExecutionDetail(
                    set.id, set.plannedSetId, set.outcome, set.position, set.kind,
                    set.reps, set.weightKg, set.durationSec, set.distanceM,
                    set.startedAt, set.finishedAt,
                )
            },
        )
    },
)

internal fun SetKind.toWire(): String = name.lowercase(Locale.ROOT)
internal fun SetOutcome.toWire(): String = name.lowercase(Locale.ROOT)
internal fun ExerciseOutcome.toWire(): String = name.lowercase(Locale.ROOT)

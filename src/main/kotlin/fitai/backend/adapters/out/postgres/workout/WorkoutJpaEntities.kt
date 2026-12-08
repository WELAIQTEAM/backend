package fitai.backend.adapters.out.postgres.workout

import fitai.backend.core.domain.model.workout.ExerciseExecution
import fitai.backend.core.domain.model.workout.PlannedExercise
import fitai.backend.core.domain.model.workout.PlannedSet
import fitai.backend.core.domain.model.workout.SetExecution
import fitai.backend.core.domain.model.workout.Workout
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EntityManager
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Entity
@Table(name = "workouts")
class WorkoutJpaEntity(
    @field:Id @field:Column(name = "id", nullable = false) var id: UUID,
    @field:Column(name = "program_id", nullable = false) var programId: UUID,
    @field:Column(name = "skipped_at") var skippedAt: Instant?,
    @field:Column(name = "user_id", length = 255, nullable = false) var userId: String,
    @field:Column(name = "title", length = 200, nullable = false) var title: String,
    @field:Column(name = "scheduled_date") var scheduledDate: LocalDate?,
    @field:Column(name = "started_at") var startedAt: Instant?,
    @field:Column(name = "finished_at") var finishedAt: Instant?,
    @field:Column(name = "notes", columnDefinition = "text") var notes: String?,
) {
    @field:Column(name = "template_id") var templateId: UUID? = null

    protected constructor() : this(UUID(0, 0), UUID(0, 0), null, "", "", null, null, null, null)

    @field:OneToMany(mappedBy = "workout", cascade = [CascadeType.ALL], orphanRemoval = true)
    var plannedExercises: MutableList<PlannedExerciseJpaEntity> = mutableListOf()

    @field:OneToMany(mappedBy = "workout", cascade = [CascadeType.ALL], orphanRemoval = true)
    var supersets: MutableList<PlannedSupersetJpaEntity> = mutableListOf()

    @field:OneToMany(mappedBy = "workout", cascade = [CascadeType.ALL], orphanRemoval = true)
    var executions: MutableList<ExerciseExecutionJpaEntity> = mutableListOf()

    fun updateFrom(domain: Workout, em: EntityManager) {
        templateId = domain.templateId
        title = domain.title
        scheduledDate = domain.scheduledDate
        startedAt = domain.startedAt
        finishedAt = domain.finishedAt
        notes = domain.notes

        val desiredSupersetIds = domain.workoutPlan.supersets.map { it.id }.toSet()
        val existingSupersetIds = supersets.map { it.id }.toSet()
        domain.workoutPlan.supersets.filter { it.id !in existingSupersetIds }.forEach { source ->
            supersets += PlannedSupersetJpaEntity(source.id).also { it.workout = this }
        }
        em.flush()
        val groupByExercise = domain.workoutPlan.supersets.flatMap { group ->
            group.exercises.map { it.id to group.id }
        }.toMap()
        plannedExercises.forEach { it.supersetId = groupByExercise[it.id] }
        em.flush()
        if (supersets.removeIf { it.id !in desiredSupersetIds }) em.flush()

        // Executions and their set results reference the plan and must be removed first.
        val desiredExecutionIds = domain.exerciseExecutions.map { it.id }.toSet()
        if (executions.removeIf { it.id !in desiredExecutionIds }) em.flush()

        val desiredPlanIds = domain.plannedExercises.map { it.id }.toSet()
        if (plannedExercises.removeIf { it.id !in desiredPlanIds }) em.flush()
        val plansById = plannedExercises.associateBy { it.id }
        domain.plannedExercises.forEach { source ->
            val target = plansById[source.id] ?: PlannedExerciseJpaEntity(source.id).also {
                it.workout = this
                plannedExercises += it
            }
            target.updateFrom(source, em)
            target.supersetId = groupByExercise[source.id]
        }
        em.flush()

        val executionsById = executions.associateBy { it.id }
        domain.exerciseExecutions.forEach { source ->
            val target = executionsById[source.id] ?: ExerciseExecutionJpaEntity(source.id).also {
                it.workout = this
                executions += it
            }
            target.updateFrom(source, em)
        }
    }
}

@Entity
@Table(name = "planned_supersets")
class PlannedSupersetJpaEntity(@field:Id @field:Column(name = "id", nullable = false) var id: UUID) {
    protected constructor() : this(UUID(0, 0))

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "workout_id", nullable = false)
    lateinit var workout: WorkoutJpaEntity
}

@Entity
@Table(name = "planned_exercises")
class PlannedExerciseJpaEntity(@field:Id @field:Column(name = "id", nullable = false) var id: UUID) {
    protected constructor() : this(UUID(0, 0))

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "workout_id", nullable = false)
    lateinit var workout: WorkoutJpaEntity

    @field:Column(name = "template_exercise_id") var templateExerciseId: UUID? = null
    @field:Column(name = "superset_id") var supersetId: UUID? = null
    @field:Column(name = "exercise_id", nullable = false) lateinit var exerciseId: UUID
    @field:Column(name = "position", nullable = false) var position: Int = 0
    @field:Column(name = "notes", columnDefinition = "text") var notes: String? = null
    @field:Column(name = "rest_seconds", nullable = false) var restSeconds: Int = 0

    @field:OneToMany(mappedBy = "plannedExercise", cascade = [CascadeType.ALL], orphanRemoval = true)
    var sets: MutableList<PlannedSetJpaEntity> = mutableListOf()

    fun updateFrom(source: PlannedExercise, em: EntityManager) {
        templateExerciseId = source.templateExerciseId
        exerciseId = source.exerciseId
        position = source.position
        notes = source.notes
        restSeconds = source.restSeconds
        val desiredIds = source.sets.map { it.id }.toSet()
        if (sets.removeIf { it.id !in desiredIds }) em.flush()
        val byId = sets.associateBy { it.id }
        source.sets.forEach { planned ->
            val target = byId[planned.id] ?: PlannedSetJpaEntity(planned.id).also {
                it.plannedExercise = this
                sets += it
            }
            target.updateFrom(planned)
        }
    }
}

@Entity
@Table(name = "planned_sets")
class PlannedSetJpaEntity(@field:Id @field:Column(name = "id", nullable = false) var id: UUID) {
    protected constructor() : this(UUID(0, 0))

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "planned_exercise_id", nullable = false)
    lateinit var plannedExercise: PlannedExerciseJpaEntity

    @field:Column(name = "position", nullable = false) var position: Int = 0
    @field:Column(name = "set_kind", length = 32, nullable = false) lateinit var kind: String
    @field:Column(name = "min_reps") var minReps: Int? = null
    @field:Column(name = "max_reps") var maxReps: Int? = null
    @field:Column(name = "target_weight_kg", precision = 8, scale = 2) var targetWeightKg: BigDecimal? = null
    @field:Column(name = "target_duration_sec") var targetDurationSec: Int? = null
    @field:Column(name = "target_distance_m", precision = 10, scale = 2) var targetDistanceM: BigDecimal? = null

    fun updateFrom(source: PlannedSet) {
        position = source.position
        kind = source.kind.toWire()
        minReps = source.targets.minReps
        maxReps = source.targets.maxReps
        targetWeightKg = source.targets.weightKg
        targetDurationSec = source.targets.durationSec
        targetDistanceM = source.targets.distanceM
    }
}

@Entity
@Table(name = "exercise_executions")
class ExerciseExecutionJpaEntity(@field:Id @field:Column(name = "id", nullable = false) var id: UUID) {
    protected constructor() : this(UUID(0, 0))

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "workout_id", nullable = false)
    lateinit var workout: WorkoutJpaEntity

    @field:Column(name = "planned_exercise_id") var plannedExerciseId: UUID? = null
    @field:Column(name = "actual_exercise_id") var actualExerciseId: UUID? = null
    @field:Column(name = "outcome", length = 16, nullable = false) lateinit var outcome: String
    @field:Column(name = "position") var position: Int? = null
    @field:Column(name = "notes", columnDefinition = "text") var notes: String? = null

    @field:OneToMany(mappedBy = "exerciseExecution", cascade = [CascadeType.ALL], orphanRemoval = true)
    var sets: MutableList<SetExecutionJpaEntity> = mutableListOf()

    fun updateFrom(source: ExerciseExecution, em: EntityManager) {
        plannedExerciseId = source.plannedExerciseId
        actualExerciseId = source.actualExerciseId
        outcome = source.outcome.toWire()
        position = source.position
        notes = source.notes
        val desiredIds = source.sets.map { it.id }.toSet()
        if (sets.removeIf { it.id !in desiredIds }) em.flush()
        val byId = sets.associateBy { it.id }
        source.sets.forEach { result ->
            val target = byId[result.id] ?: SetExecutionJpaEntity(result.id).also {
                it.exerciseExecution = this
                sets += it
            }
            target.updateFrom(result)
        }
    }
}

@Entity
@Table(name = "set_executions")
class SetExecutionJpaEntity(@field:Id @field:Column(name = "id", nullable = false) var id: UUID) {
    protected constructor() : this(UUID(0, 0))

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "exercise_execution_id", nullable = false)
    lateinit var exerciseExecution: ExerciseExecutionJpaEntity

    @field:Column(name = "planned_set_id") var plannedSetId: UUID? = null
    @field:Column(name = "outcome", length = 16, nullable = false) lateinit var outcome: String
    @field:Column(name = "position") var position: Int? = null
    @field:Column(name = "set_kind", length = 32) var kind: String? = null
    @field:Column(name = "reps") var reps: Int? = null
    @field:Column(name = "weight_kg", precision = 8, scale = 2) var weightKg: BigDecimal? = null
    @field:Column(name = "duration_sec") var durationSec: Int? = null
    @field:Column(name = "distance_m", precision = 10, scale = 2) var distanceM: BigDecimal? = null

    @field:Column(name = "started_at") var startedAt: Instant? = null
    @field:Column(name = "finished_at") var finishedAt: Instant? = null

    fun updateFrom(source: SetExecution) {
        plannedSetId = source.plannedSetId
        outcome = source.outcome.toWire()
        position = source.position
        kind = source.kind?.toWire()
        reps = source.actualValues?.reps
        weightKg = source.actualValues?.weightKg
        durationSec = source.actualValues?.durationSec
        distanceM = source.actualValues?.distanceM
        startedAt = source.startedAt
        finishedAt = source.finishedAt
    }
}

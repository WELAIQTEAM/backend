package fitai.backend.core.application.commands.workout

import fitai.backend.core.domain.model.template.StartExerciseReplacement
import fitai.backend.core.domain.model.workout.ReplacementTargets
import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.core.ports.template.TemplateRepository
import fitai.backend.core.ports.workout.WorkoutExerciseCatalog
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.*
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

data class CreateWorkoutCommand(
    val userId: String,
    val templateId: UUID,
    val replacements: List<StartExerciseReplacement> = emptyList(),
    val exerciseOrder: List<UUID>? = null,
    val idempotencyKey: UUID? = null,
    val dissolveSupersetIds: List<UUID> = emptyList(),
    val detachTemplateExerciseIds: List<UUID> = emptyList(),
) {
    // UUIDs have fixed string representations. Order matters only for the exercise order.
    fun requestSignature(): String {
        val swaps = replacements.sortedBy { it.templateExerciseId }
            .joinToString(",") { "${it.templateExerciseId}=${it.exerciseId}" + if (it.useInFutureWorkouts) ":future" else "" }
        val base = "$templateId|$swaps|${exerciseOrder?.joinToString(",") ?: "default"}"
        return buildString {
            append(base)
            if (dissolveSupersetIds.isNotEmpty()) append("|dissolve=").append(dissolveSupersetIds.sorted().joinToString(","))
            if (detachTemplateExerciseIds.isNotEmpty()) append("|detach=").append(detachTemplateExerciseIds.sorted().joinToString(","))
        }
    }
}

@Service
class CreateWorkoutCommandHandler(
    private val programRepository: ProgramRepository,
    private val templateRepository: TemplateRepository,
    private val workoutRepository: WorkoutRepository,
    private val exerciseCatalog: WorkoutExerciseCatalog,
    private val clock: Clock,
) {
    @Transactional
    fun create(command: CreateWorkoutCommand): DomainResult<UUID> {
        if (!programRepository.lockOwner(command.userId)) return DomainResult.failure("profile.required", "Create your profile first")
        val key = command.idempotencyKey
        if (key != null) {
            workoutRepository.findStart(command.userId, key)?.let { previous ->
                if (previous.signature != command.requestSignature())
                    return DomainResult.failure("workout.start.key.conflict", "Idempotency key already used for a different start")
                val id = previous.workoutId ?: return DomainResult.failure("workout.not_found", "Workout was not found")
                return DomainResult.success(id)
            }
        }
        val template = templateRepository.find(command.userId, command.templateId)
            ?: return DomainResult.failure("template.not_found", "Workout template was not found")
        val program = requireNotNull(programRepository.find(command.userId, template.programId))
        val now = clock.instant()
        return program.checkStart().flatMap {
            workoutRepository.findInProgress(command.userId)?.let { return activeWorkoutFailure(it.id) }
            val targets = mutableMapOf<UUID, ReplacementTargets>()
            val replaced = templateRepository.resolve(template).replaceRows(command.replacements) { id ->
                targets[id] ?: exerciseCatalog.measurementType(id)?.let { type ->
                    ReplacementTargets(type, workoutRepository.lastPerformedSets(command.userId, id)).also { targets[id] = it }
                }
            }
            replaced.flatMap { preview ->
                preview.customizeStart(
                    exerciseOrder = command.exerciseOrder,
                    dissolveSupersetIds = command.dissolveSupersetIds,
                    detachTemplateExerciseIds = command.detachTemplateExerciseIds,
                ).flatMap { it.plan(exerciseCatalog::measurementType) }.map { plan ->
                    val workout = Workout.startFromTemplate(command.userId, program.id, template.id, template.title, plan, now)
                    val future = command.replacements.filter { it.useInFutureWorkouts }.map { it.templateExerciseId }.toSet()
                    if (future.isNotEmpty()) {
                        val rows = preview.exercises.associateBy { it.templateExerciseId }
                        templateRepository.save(template.copy(exercises = template.exercises.map { row ->
                            if (row.templateExerciseId in future) rows.getValue(row.templateExerciseId) else row
                        }))
                    }
                    workoutRepository.save(workout)
                    if (key != null) workoutRepository.recordStart(workout.id, key, command.requestSignature())
                    workout.id
                }
            }
        }
    }
}

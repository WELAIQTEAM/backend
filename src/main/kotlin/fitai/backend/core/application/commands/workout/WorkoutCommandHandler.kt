package fitai.backend.core.application.commands.workout

import fitai.backend.core.domain.model.workout.PlannedExerciseDraft
import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.core.ports.workout.WorkoutExerciseCatalog
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.application.port.out.DomainEventDispatcher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import fitai.backend.core.domain.model.program.*
import fitai.backend.core.ports.program.ProgramRepository
import fitai.backend.core.application.commands.program.ProgramClosure
import fitai.backend.core.domain.model.workout.events.WorkoutStatusChanged
import org.springframework.context.ApplicationEventPublisher
import java.time.LocalDate
import java.time.Clock
import java.util.*

@Service
@Transactional
class WorkoutCommandHandler(
    private val workouts: WorkoutRepository,
    private val programRepository: ProgramRepository,
    private val programClosure: ProgramClosure,
    private val events: ApplicationEventPublisher,
    private val exercises: WorkoutExerciseCatalog,
    private val clock: Clock,
    private val domainEventDispatcher: DomainEventDispatcher,
) {

    fun updateMetadata(command: UpdateWorkoutMetadataCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) {
            val program = programRepository.find(command.userId, it.programId) ?: return@change missingProgram()
            val check = program.checkDate(command.scheduledDate)
            if (check is DomainResult.Failure) return@change check
            it.changeMetadata(command.title, command.scheduledDate, command.notes)
        }

    fun replacePlan(command: ReplaceWorkoutPlanCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { workout ->
            val drafts = mutableListOf<PlannedExerciseDraft>()
            for (item in command.exercises) {
                val type = exercises.measurementType(item.exerciseId)
                    ?: return@change failure("exercise.not_found", "Exercise was not found")
                drafts += PlannedExerciseDraft(item.exerciseId, type, item.notes, item.sets, item.restSeconds)
            }
            workout.replacePlan(drafts)
        }

    fun createSuperset(command: CreateWorkoutSupersetCommand): DomainResult<UUID> =
        change(command.userId, command.workoutId) { it.createSuperset(command.plannedExerciseIds) }

    fun reorderExercises(command: ReorderWorkoutExercisesCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { it.reorderExercises(command.plannedExerciseIds) }

    fun updateSuperset(command: UpdateWorkoutSupersetCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { it.updateSuperset(command.supersetId, command.plannedExerciseIds) }

    fun removeSuperset(command: RemoveWorkoutSupersetCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { it.removeSuperset(command.supersetId) }

    fun start(command: WorkoutByIdCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { workout ->
            val program = programRepository.find(command.userId, workout.programId) ?: return@change missingProgram()
            val check = program.checkStart(LocalDate.now(clock))
            if (check is DomainResult.Failure) return@change check
            val current = workouts.findInProgress(command.userId)
            if (current != null && current.id != workout.id) return@change activeWorkoutFailure(current.id)
            workout.start(clock.instant())
        }

    fun delete(command: WorkoutByIdCommand): DomainResult<Unit> {
        if (!programRepository.lockOwner(command.userId)) return failure("profile.required", "Create your profile before using workouts")
        val workout = workouts.findForUpdate(command.userId, command.workoutId)
            ?: return failure("not_found", "Workout was not found")
        if (!workout.canDelete()) return failure("delete.forbidden", "Only a scheduled workout can be deleted")
        val program = programRepository.find(command.userId, workout.programId) ?: return missingProgram()
        if (program.activatedAt != null && programRepository.counts(program.id).total <= 1) {
            return programConflict("An activated program must retain at least one workout")
        }
        workouts.delete(workout)
        programClosure.closeIfComplete(program, clock.instant())
        return DomainResult.Success(Unit)
    }

    fun addExercise(command: AddWorkoutExerciseCommand): DomainResult<UUID> =
        change(command.userId, command.workoutId) { workout ->
            if (exercises.measurementType(command.exerciseId) == null) return@change failure("exercise.not_found", "Exercise was not found")
            workout.addExercise(command.exerciseId, command.notes)
        }

    fun recordPlannedExerciseSet(command: RecordPlannedExerciseSetCommand): DomainResult<UUID> =
        change(command.userId, command.workoutId) { workout ->
            val planned = workout.plannedExercises.firstOrNull { it.id == command.plannedExerciseId }
                ?: return@change failure("planned_exercise.not_found", "Planned exercise was not found")
            val existing = workout.exerciseExecutions.firstOrNull { it.plannedExerciseId == planned.id }
            val exerciseId = command.actualExerciseId ?: existing?.actualExerciseId ?: planned.exerciseId
            val type = exercises.measurementType(exerciseId)
                ?: return@change failure("exercise.not_found", "Exercise was not found")
            workout.recordPlannedExerciseSet(planned.id, command.actualExerciseId, command.values, type)
        }

    fun changeSelectedExercise(command: ChangeSelectedExerciseCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { workout ->
            if (exercises.measurementType(command.actualExerciseId) == null) {
                return@change failure("exercise.not_found", "Exercise was not found")
            }
            workout.changeSelectedExercise(command.executionId, command.actualExerciseId, command.notes)
        }

    fun updateExecutionNotes(command: UpdateExecutionNotesCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { it.updateExecutionNotes(command.executionId, command.notes) }

    fun cancelExerciseSelection(command: CancelExerciseSelectionCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { it.cancelExerciseSelection(command.executionId) }

    fun skipExercise(command: SkipPlannedExerciseCommand): DomainResult<UUID> =
        change(command.userId, command.workoutId) { it.skipExercise(command.plannedExerciseId) }

    fun recordSet(command: RecordWorkoutSetCommand): DomainResult<UUID> =
        change(command.userId, command.workoutId) { workout ->
            val execution = workout.exerciseExecutions.firstOrNull { it.id == command.executionId }
                ?: return@change failure("exercise_execution.not_found", "Exercise execution was not found")
            val exerciseId = execution.actualExerciseId
                ?: return@change failure("exercise.skipped", "Exercise is skipped")
            val type = exercises.measurementType(exerciseId)
                ?: return@change failure("exercise.not_found", "Exercise was not found")
            workout.recordSet(command.executionId, command.values, type)
        }

    fun updateSet(command: UpdateWorkoutSetCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { workout ->
            val execution = workout.exerciseExecutions.firstOrNull { parent ->
                parent.sets.any { it.id == command.setId }
            } ?: return@change failure("set_execution.not_found", "Set execution was not found")
            val exerciseId = execution.actualExerciseId
                ?: return@change failure("exercise.not_found", "Exercise was not found")
            val type = exercises.measurementType(exerciseId)
                ?: return@change failure("exercise.not_found", "Exercise was not found")
            workout.updateSet(command.setId, command.values, type)
        }

    fun deleteSet(command: DeleteWorkoutSetCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { it.deleteSet(command.setId) }

    fun finish(command: FinishWorkoutCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) {
            it.finishWithSkips(clock.instant(), command.confirmSkips, command.expectedExercises, command.expectedSets)
        }

    fun correctFinishTime(command: CorrectWorkoutFinishTimeCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { it.correctFinishTime(command.finishedAt) }

    fun correctSkippedExercise(command: CorrectSkippedExerciseCommand): DomainResult<Unit> =
        change(command.userId, command.workoutId) { workout ->
            val type = exercises.measurementType(command.actualExerciseId)
                ?: return@change failure("exercise.not_found", "Exercise was not found")
            workout.correctSkippedExercise(command.executionId, command.actualExerciseId, command.sets, command.notes, type)
        }

    private fun <T> change(userId: String, workoutId: UUID, operation: (Workout) -> DomainResult<T>): DomainResult<T> {
        if (!programRepository.lockOwner(userId)) return failure("profile.required", "Create your profile before using workouts")
        val workout = workouts.findForUpdate(userId, workoutId)
            ?: return failure("not_found", "Workout was not found")
        if (workout.skippedAt != null) return programConflict("Skipped workout is closed")
        val result = operation(workout)
        if (result is DomainResult.Success) {
            workouts.save(workout)
            workout.domainEvents.filterIsInstance<WorkoutStatusChanged>().forEach(events::publishEvent)
            domainEventDispatcher.dispatch(workout.domainEvents.filterNot { it is WorkoutStatusChanged })
            workout.clearDomainEvents()
        }
        return result
    }

    private fun <T> failure(code: String, message: String): DomainResult<T> =
        DomainResult.Failure(DomainError("workout.$code", message))
}

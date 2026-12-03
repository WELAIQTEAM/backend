package fitai.backend.adapters.`in`.http.workout

import fitai.backend.core.application.commands.workout.*
import fitai.backend.core.application.queries.workout.*
import fitai.backend.shared.domain.fold
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.RestController
import java.util.*

@RestController
class WorkoutController(
    private val request: HttpServletRequest,
    private val commands: WorkoutCommandHandler,
    private val listWorkouts: ListWorkoutsQueryHandler,
    private val getWorkout: GetWorkoutQueryHandler,
    private val getCompletionPreview: GetCompletionPreviewQueryHandler,
    private val createWorkoutCommandHandler: CreateWorkoutCommandHandler,
    private val removePlannedExerciseHandler: RemovePlannedExerciseHandler,
    private val replacePlannedExerciseHandler: ReplacePlannedExerciseHandler,
    private val changeExerciseRestHandler: ChangeExerciseRestHandler,
) : WorkoutApi {
    override fun list(
        jwt: Jwt,
        status: List<String>?,
        scheduledFrom: String?,
        scheduledTo: String?,
        limit: Int,
        offset: Int,
        programId: UUID?,
    ): ResponseEntity<*> {
        val query = ListWorkoutsQuery(
            userId = userId(jwt),
            status = status,
            programId = programId,
            scheduledFrom = scheduledFrom?.let(::parseWorkoutDate),
            scheduledTo = scheduledTo?.let(::parseWorkoutDate),
            limit = limit,
            offset = offset,
        )

        return listWorkouts.handle(query)
            .fold(
                onSuccess = { ResponseEntity.ok(it.map(WorkoutDetail::toHttp)) },
                onFailure = { workoutErrorResponse(request, HttpStatus.UNPROCESSABLE_CONTENT, it) },
            )
    }

    override fun create(jwt: Jwt, body: CreateWorkoutRequest): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)

        val command = CreateWorkoutCommand(
            userId = userId,
            programId = body.programId,
            title = body.title,
            scheduledDate = body.scheduledDate?.let(::parseWorkoutDate),
            startNow = body.startNow,
            exercises = body.exercises.map { it.toCommand() },
        )

        return createWorkoutCommandHandler.create(command)
            .fold(
                onSuccess = {
                    ResponseEntity.status(HttpStatus.CREATED).body(workoutResponse(userId, it))
                },
                onFailure = {
                    throw WorkoutHttpException(it)
                }
            )
    }

    override fun get(jwt: Jwt, workoutId: UUID): ResponseEntity<*> {
        val query = GetWorkoutQuery(userId = userId(jwt), workoutId = workoutId)
        return getWorkout.handle(query).fold(
            onSuccess = { ResponseEntity.ok(it.toHttp()) },
            onFailure = { workoutErrorResponse(request, HttpStatus.NOT_FOUND, it) },
        )
    }

    override fun updateMetadata(
        jwt: Jwt,
        workoutId: UUID,
        body: UpdateWorkoutRequest
    ): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        val command = UpdateWorkoutMetadataCommand(
            userId, workoutId, body.title, parseWorkoutDate(body.scheduledDate), body.notes,
        )

        return commands.updateMetadata(command).fold(
            onSuccess = { ResponseEntity.ok(workoutResponse(userId, workoutId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun delete(jwt: Jwt, workoutId: UUID): ResponseEntity<Void> {
        val command = WorkoutByIdCommand(userId(jwt), workoutId)

        return commands.delete(command).fold(
            onSuccess = { ResponseEntity.noContent().build() },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun replacePlan(
        jwt: Jwt,
        workoutId: UUID,
        body: ReplaceWorkoutPlanRequest
    ): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        val command = ReplaceWorkoutPlanCommand(
            userId, workoutId, body.exercises.map { it.toCommand() },
        )

        return commands.replacePlan(command).fold(
            onSuccess = { ResponseEntity.ok(workoutResponse(userId, workoutId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun changePlannedExerciseRest(
        jwt: Jwt,
        workoutId: UUID,
        plannedExerciseId: UUID,
        body: UpdateExerciseRestRequest
    ): ResponseEntity<WorkoutResponse> {
        val user = userId(jwt)
        val seconds = body.restSeconds ?: throw IllegalArgumentException("rest_seconds is required")
        return changeExerciseRestHandler.handle(ChangeExerciseRestCommand(user, workoutId, plannedExerciseId, seconds))
            .fold(
                onSuccess = { ResponseEntity.ok(workoutResponse(user, workoutId)) },
                onFailure = { throw WorkoutHttpException(it) },
            )
    }

    override fun removePlannedExercise(jwt: Jwt, workoutId: UUID, plannedExerciseId: UUID): ResponseEntity<Void> =
        removePlannedExerciseHandler
            .removePlannedExercise(
                RemovePlannedExerciseCommand(userId(jwt), workoutId, plannedExerciseId)
            ).fold(
                onSuccess = { ResponseEntity.noContent().build() },
                onFailure = { throw WorkoutHttpException(it) },
            )

    override fun replacePlannedExercise(
        jwt: Jwt,
        workoutId: UUID,
        plannedExerciseId: UUID,
        body: ReplacePlannedExerciseRequest
    ): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        return replacePlannedExerciseHandler.replacePlannedExercise(
            ReplacePlannedExerciseCommand(userId, workoutId, plannedExerciseId, body.exerciseId),
        ).fold(
            onSuccess = { ResponseEntity.ok(workoutResponse(userId, workoutId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun reorderExercises(
        jwt: Jwt,
        workoutId: UUID,
        body: ReorderWorkoutExercisesRequest
    ): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        return commands.reorderExercises(ReorderWorkoutExercisesCommand(userId, workoutId, body.plannedExerciseIds))
            .fold(
                onSuccess = { ResponseEntity.ok(workoutResponse(userId, workoutId)) },
                onFailure = { throw WorkoutHttpException(it) },
            )
    }

    override fun createSuperset(jwt: Jwt, workoutId: UUID, body: SupersetRequest): ResponseEntity<WorkoutResponse> {
        val user = userId(jwt)
        val command = CreateWorkoutSupersetCommand(user, workoutId, body.plannedExerciseIds)

        return commands.createSuperset(command).fold(
            onSuccess = {
                ResponseEntity.status(HttpStatus.CREATED).body(workoutResponse(user, workoutId))
            },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun updateSuperset(
        jwt: Jwt,
        workoutId: UUID,
        supersetId: UUID,
        body: SupersetRequest
    ): ResponseEntity<WorkoutResponse> {
        val user = userId(jwt)
        return commands.updateSuperset(
            UpdateWorkoutSupersetCommand(user, workoutId, supersetId, body.plannedExerciseIds)
        ).fold(
            onSuccess = { ResponseEntity.ok(workoutResponse(user, workoutId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun removeSuperset(jwt: Jwt, workoutId: UUID, supersetId: UUID): ResponseEntity<WorkoutResponse> {
        val user = userId(jwt)
        return commands.removeSuperset(
            RemoveWorkoutSupersetCommand(user, workoutId, supersetId)
        ).fold(
            onSuccess = { ResponseEntity.ok(workoutResponse(user, workoutId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun start(jwt: Jwt, workoutId: UUID): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        val command = WorkoutByIdCommand(userId, workoutId)

        return commands.start(command).fold(
            onSuccess = { ResponseEntity.ok(workoutResponse(userId, workoutId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun addExercise(
        jwt: Jwt,
        workoutId: UUID,
        body: AddWorkoutExerciseRequest
    ): ResponseEntity<WorkoutIdResponse> =
        commands.addExercise(AddWorkoutExerciseCommand(userId(jwt), workoutId, body.exerciseId, body.notes)).fold(
            onSuccess = { ResponseEntity.status(HttpStatus.CREATED).body(WorkoutIdResponse(it)) },
            onFailure = { throw WorkoutHttpException(it) },
        )

    override fun recordPlannedExerciseSet(
        jwt: Jwt,
        workoutId: UUID,
        plannedExerciseId: UUID,
        body: RecordPlannedExerciseSetRequest
    ): ResponseEntity<WorkoutIdResponse> =
        commands.recordPlannedExerciseSet(
            RecordPlannedExerciseSetCommand(
                userId(jwt),
                workoutId,
                plannedExerciseId,
                body.actualExerciseId,
                body.set.toValues()
            )
        ).fold(
            onSuccess = { ResponseEntity.status(HttpStatus.CREATED).body(WorkoutIdResponse(it)) },
            onFailure = { throw WorkoutHttpException(it) },
        )

    override fun changeSelectedExercise(
        jwt: Jwt, workoutId: UUID, executionId: UUID, body: ChangeSelectedExerciseRequest,
    ): ResponseEntity<WorkoutIdResponse> {
        val command = ChangeSelectedExerciseCommand(
            userId(jwt), workoutId, executionId, body.actualExerciseId, body.notes,
        )

        return commands.changeSelectedExercise(command).fold(
            onSuccess = { ResponseEntity.ok(WorkoutIdResponse(executionId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun updateExecutionNotes(
        jwt: Jwt, workoutId: UUID, executionId: UUID, body: UpdateExecutionNotesRequest,
    ): ResponseEntity<WorkoutIdResponse> {
        val command = UpdateExecutionNotesCommand(
            userId(jwt), workoutId, executionId, body.notes,
        )

        return commands.updateExecutionNotes(command).fold(
            onSuccess = { ResponseEntity.ok(WorkoutIdResponse(executionId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun cancelExerciseSelection(jwt: Jwt, workoutId: UUID, executionId: UUID): ResponseEntity<Void> {
        val command = CancelExerciseSelectionCommand(userId(jwt), workoutId, executionId)

        return commands.cancelExerciseSelection(command).fold(
            onSuccess = { ResponseEntity.noContent().build() },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun correctSkippedExercise(
        jwt: Jwt, workoutId: UUID, executionId: UUID, body: CorrectSkippedExerciseRequest,
    ): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        val command = CorrectSkippedExerciseCommand(
            userId, workoutId, executionId, body.actualExerciseId, body.sets.map { it.toValues() }, body.notes,
        )

        return commands.correctSkippedExercise(command).fold(
            onSuccess = { ResponseEntity.ok(workoutResponse(userId, workoutId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun skipExercise(jwt: Jwt, workoutId: UUID, plannedExerciseId: UUID): ResponseEntity<WorkoutIdResponse> {
        val command = SkipPlannedExerciseCommand(userId(jwt), workoutId, plannedExerciseId)

        return commands.skipExercise(command).fold(
            onSuccess = { ResponseEntity.ok(WorkoutIdResponse(it)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun updateSet(
        jwt: Jwt,
        workoutId: UUID,
        setId: UUID,
        body: SetExecutionRequest
    ): ResponseEntity<WorkoutIdResponse> {
        val command = UpdateWorkoutSetCommand(userId(jwt), workoutId, setId, body.toValues())

        return commands.updateSet(command).fold(
            onSuccess = { ResponseEntity.ok(WorkoutIdResponse(setId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun deleteSet(jwt: Jwt, workoutId: UUID, setId: UUID): ResponseEntity<Void> {
        val command = DeleteWorkoutSetCommand(userId(jwt), workoutId, setId)

        return commands.deleteSet(command).fold(
            onSuccess = { ResponseEntity.noContent().build() },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun completionPreview(jwt: Jwt, workoutId: UUID): ResponseEntity<*> {
        val query = GetCompletionPreviewQuery(userId = userId(jwt), workoutId = workoutId)
        return getCompletionPreview.handle(query).fold(
            onSuccess = { ResponseEntity.ok(it.toHttp()) },
            onFailure = { workoutErrorResponse(request, HttpStatus.NOT_FOUND, it) },
        )
    }

    override fun finish(jwt: Jwt, workoutId: UUID, body: FinishWorkoutRequest): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        val command = FinishWorkoutCommand(
            userId, workoutId, body.confirmSkips, body.skipPlannedExerciseIds, body.skipPlannedSetIds,
        )

        return commands.finish(command).fold(
            onSuccess = { ResponseEntity.ok(workoutResponse(userId, workoutId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    override fun correctFinishTime(
        jwt: Jwt, workoutId: UUID, body: CorrectWorkoutFinishTimeRequest,
    ): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        val command = CorrectWorkoutFinishTimeCommand(
            userId, workoutId, parseWorkoutInstant(body.finishedAtMs),
        )

        return commands.correctFinishTime(command).fold(
            onSuccess = { ResponseEntity.ok(workoutResponse(userId, workoutId)) },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    private fun workoutResponse(userId: String, workoutId: UUID): WorkoutResponse {
        val query = GetWorkoutQuery(userId = userId, workoutId = workoutId)
        return getWorkout.handle(query).fold(
            onSuccess = { it.toHttp() },
            onFailure = { throw WorkoutHttpException(it) },
        )
    }

    private fun userId(jwt: Jwt): String = requireNotNull(jwt.subject)
}

package fitai.backend.adapters.`in`.http.workout

import fitai.backend.core.application.commands.workout.*
import fitai.backend.core.application.queries.workout.*
import fitai.backend.core.domain.model.template.StartExerciseReplacement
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
    private val deleteWorkoutHandler: DeleteWorkoutHandler,
    private val commands: WorkoutCommandHandler,
    private val listWorkouts: ListWorkoutsQueryHandler,
    private val getWorkout: GetWorkoutQueryHandler,
    private val getCompletionPreview: GetCompletionPreviewQueryHandler,
    private val createWorkoutCommandHandler: CreateWorkoutCommandHandler,
    private val removePlannedExerciseHandler: RemovePlannedExerciseHandler,
    private val previewReplacementHandler: PreviewReplacementQueryHandler,
    private val replacePlannedExerciseHandler: ReplacePlannedExerciseHandler,
    private val changeExerciseRestHandler: ChangeExerciseRestHandler,
) : WorkoutApi {
    override fun list(
        jwt: Jwt,
        status: List<String>?,
        limit: Int,
        offset: Int,
        programId: UUID?,
        sort: String,
    ): ResponseEntity<*> {
        val query = ListWorkoutsQuery(
            userId = userId(jwt),
            status = status,
            programId = programId,
            sort = sort,
            limit = limit,
            offset = offset,
        )

        return listWorkouts.handle(query)
            .fold(
                onSuccess = { ResponseEntity.ok(it.map(WorkoutDetail::toHttp)) },
                onFailure = { workoutErrorResponse(request, HttpStatus.UNPROCESSABLE_CONTENT, it) },
            )
    }

    override fun previewReplacement(jwt: Jwt, body: PreviewReplacementRequest): ResponseEntity<*> {
        val query = PreviewReplacementQuery(
            userId = userId(jwt),
            templateId = body.templateId,
            templateExerciseId = body.templateExerciseId,
            exerciseId = body.exerciseId,
        )
        return previewReplacementHandler.handle(query).fold(
            onSuccess = { ResponseEntity.ok(it) },
            onFailure = { workoutErrorResponse(request, workoutStatus(it), it) },
        )
    }

    override fun create(jwt: Jwt, key: UUID?, body: CreateWorkoutRequest): ResponseEntity<*> {
        val query = CreateWorkoutCommand(
            userId = userId(jwt),
            templateId = body.templateId,
            replacements = body.replacements.map { StartExerciseReplacement(it.templateExerciseId, it.exerciseId, it.useInFutureWorkouts) },
            exerciseOrder = body.exerciseOrder,
            dissolveSupersetIds = body.dissolveSupersetIds,
            detachTemplateExerciseIds = body.detachTemplateExerciseIds,
            idempotencyKey = key,
        )
        return createWorkoutCommandHandler.create(query).fold(
            onSuccess = { ResponseEntity.status(HttpStatus.CREATED).body(workoutResponse(query.userId, it)) },
            onFailure = { workoutErrorResponse(request, workoutStatus(it), it) },
        )
    }

    override fun get(jwt: Jwt, workoutId: UUID): ResponseEntity<*> {
        val query = GetWorkoutQuery(userId = userId(jwt), workoutId = workoutId)
        return getWorkout.handle(query).fold(
            onSuccess = { ResponseEntity.ok(it.toHttp()) },
            onFailure = { workoutErrorResponse(request, HttpStatus.NOT_FOUND, it) },
        )
    }

    override fun delete(jwt: Jwt, workoutId: UUID): ResponseEntity<*> {
        val query = DeleteWorkoutCommand(userId = userId(jwt), workoutId = workoutId)
        return deleteWorkoutHandler.handle(query).fold(
            onSuccess = { ResponseEntity.noContent().build<Void>() },
            onFailure = { workoutErrorResponse(request, workoutStatus(it), it) },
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
    ): ResponseEntity<*> {
        val query = ReplacePlannedExerciseCommand(
            userId = userId(jwt),
            workoutId = workoutId,
            plannedExerciseId = plannedExerciseId,
            exerciseId = body.exerciseId,
            useInFutureWorkouts = body.useInFutureWorkouts,
        )
        return replacePlannedExerciseHandler.replacePlannedExercise(query).fold(
            onSuccess = { ResponseEntity.ok(workoutResponse(query.userId, workoutId)) },
            onFailure = { workoutErrorResponse(request, workoutStatus(it), it) },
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

package fitai.backend.adapters.`in`.http.workout

import fitai.backend.core.application.commands.workout.*
import fitai.backend.core.application.queries.workout.GetCompletionPreviewQuery
import fitai.backend.core.application.queries.workout.GetCompletionPreviewQueryHandler
import fitai.backend.core.application.queries.workout.GetWorkoutQuery
import fitai.backend.core.application.queries.workout.GetWorkoutQueryHandler
import fitai.backend.core.application.queries.workout.ListWorkoutsQuery
import fitai.backend.core.application.queries.workout.ListWorkoutsQueryHandler
import fitai.backend.shared.domain.fold
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
class WorkoutController(
    private val commands: WorkoutCommandHandler,
    private val listWorkouts: ListWorkoutsQueryHandler,
    private val getWorkout: GetWorkoutQueryHandler,
    private val getCompletionPreview: GetCompletionPreviewQueryHandler,
    private val createWorkoutCommandHandler: CreateWorkoutCommandHandler,
) : WorkoutApi {
    override fun list(
        jwt: Jwt, status: String?, scheduledFrom: String?, scheduledTo: String?, limit: Int, offset: Int,
    ): ResponseEntity<List<WorkoutSummaryResponse>> {
        val query = ListWorkoutsQuery(
            userId = userId(jwt),
            status = status,
            scheduledFrom = scheduledFrom?.let(::parseWorkoutDate),
            scheduledTo = scheduledTo?.let(::parseWorkoutDate),
            limit = limit,
            offset = offset,
        )

        return listWorkouts.handle(query)
            .fold(
                onSuccess = { ResponseEntity.ok(it.map { workout -> workout.toHttp() }) },
                onFailure = { throw IllegalArgumentException(it.message) },
            )
    }

    override fun create(jwt: Jwt, body: CreateWorkoutRequest): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)

        val command = CreateWorkoutCommand(
            userId = userId,
            title = body.title,
            scheduledDate = body.scheduledDate?.let(::parseWorkoutDate),
            startNow = body.startNow,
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

    override fun get(jwt: Jwt, workoutId: UUID): ResponseEntity<WorkoutResponse> =
        ResponseEntity.ok(workoutResponse(userId(jwt), workoutId))

    override fun updateMetadata(
        jwt: Jwt,
        workoutId: UUID,
        body: UpdateWorkoutRequest
    ): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        commands.updateMetadata(
            UpdateWorkoutMetadataCommand(
                userId, workoutId, body.title, parseWorkoutDate(body.scheduledDate), body.notes,
            )
        ).valueOrThrowHttpException()
        return ResponseEntity.ok(workoutResponse(userId, workoutId))
    }

    override fun delete(jwt: Jwt, workoutId: UUID): ResponseEntity<Void> {
        commands.delete(WorkoutByIdCommand(userId(jwt), workoutId)).valueOrThrowHttpException()
        return ResponseEntity.noContent().build()
    }

    override fun replacePlan(
        jwt: Jwt,
        workoutId: UUID,
        body: ReplaceWorkoutPlanRequest
    ): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        commands.replacePlan(
            ReplaceWorkoutPlanCommand(
                userId, workoutId, body.exercises.map { it.toCommand() },
            )
        ).valueOrThrowHttpException()
        return ResponseEntity.ok(workoutResponse(userId, workoutId))
    }

    override fun start(jwt: Jwt, workoutId: UUID): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        commands.start(WorkoutByIdCommand(userId, workoutId)).valueOrThrowHttpException()
        return ResponseEntity.ok(workoutResponse(userId, workoutId))
    }

    override fun selectExercise(
        jwt: Jwt, workoutId: UUID, body: SelectWorkoutExerciseRequest,
    ): ResponseEntity<WorkoutIdResponse> {
        val id = commands.selectExercise(
            SelectWorkoutExerciseCommand(
                userId(jwt), workoutId, body.actualExerciseId, body.plannedExerciseId, body.notes,
            )
        ).valueOrThrowHttpException()
        return ResponseEntity.status(HttpStatus.CREATED).body(WorkoutIdResponse(id))
    }

    override fun changeSelectedExercise(
        jwt: Jwt, workoutId: UUID, executionId: UUID, body: ChangeSelectedExerciseRequest,
    ): ResponseEntity<WorkoutIdResponse> {
        commands.changeSelectedExercise(
            ChangeSelectedExerciseCommand(
                userId(jwt), workoutId, executionId, body.actualExerciseId, body.notes,
            )
        ).valueOrThrowHttpException()
        return ResponseEntity.ok(WorkoutIdResponse(executionId))
    }

    override fun updateExecutionNotes(
        jwt: Jwt, workoutId: UUID, executionId: UUID, body: UpdateExecutionNotesRequest,
    ): ResponseEntity<WorkoutIdResponse> {
        commands.updateExecutionNotes(
            UpdateExecutionNotesCommand(
                userId(jwt), workoutId, executionId, body.notes,
            )
        ).valueOrThrowHttpException()
        return ResponseEntity.ok(WorkoutIdResponse(executionId))
    }

    override fun cancelExerciseSelection(jwt: Jwt, workoutId: UUID, executionId: UUID): ResponseEntity<Void> {
        commands.cancelExerciseSelection(CancelExerciseSelectionCommand(userId(jwt), workoutId, executionId))
            .valueOrThrowHttpException()
        return ResponseEntity.noContent().build()
    }

    override fun correctSkippedExercise(
        jwt: Jwt, workoutId: UUID, executionId: UUID, body: CorrectSkippedExerciseRequest,
    ): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        commands.correctSkippedExercise(
            CorrectSkippedExerciseCommand(
                userId, workoutId, executionId, body.actualExerciseId, body.sets.map { it.toValues() }, body.notes,
            )
        ).valueOrThrowHttpException()
        return ResponseEntity.ok(workoutResponse(userId, workoutId))
    }

    override fun skipExercise(jwt: Jwt, workoutId: UUID, plannedExerciseId: UUID): ResponseEntity<WorkoutIdResponse> {
        val id = commands.skipExercise(SkipPlannedExerciseCommand(userId(jwt), workoutId, plannedExerciseId))
            .valueOrThrowHttpException()
        return ResponseEntity.ok(WorkoutIdResponse(id))
    }

    override fun recordSet(
        jwt: Jwt, workoutId: UUID, executionId: UUID, body: SetExecutionRequest,
    ): ResponseEntity<WorkoutIdResponse> {
        val id = commands.recordSet(
            RecordWorkoutSetCommand(
                userId(jwt), workoutId, executionId, body.toValues(),
            )
        ).valueOrThrowHttpException()
        return ResponseEntity.status(HttpStatus.CREATED).body(WorkoutIdResponse(id))
    }

    override fun updateSet(
        jwt: Jwt,
        workoutId: UUID,
        setId: UUID,
        body: SetExecutionRequest
    ): ResponseEntity<WorkoutIdResponse> {
        commands.updateSet(UpdateWorkoutSetCommand(userId(jwt), workoutId, setId, body.toValues()))
            .valueOrThrowHttpException()
        return ResponseEntity.ok(WorkoutIdResponse(setId))
    }

    override fun deleteSet(jwt: Jwt, workoutId: UUID, setId: UUID): ResponseEntity<Void> {
        commands.deleteSet(DeleteWorkoutSetCommand(userId(jwt), workoutId, setId)).valueOrThrowHttpException()
        return ResponseEntity.noContent().build()
    }

    override fun completionPreview(jwt: Jwt, workoutId: UUID): ResponseEntity<CompletionPreviewResponse> {
        val preview = getCompletionPreview.handle(GetCompletionPreviewQuery(userId(jwt), workoutId))
            ?: throw WorkoutHttpException.notFound()
        return ResponseEntity.ok(preview.toHttp())
    }

    override fun finish(jwt: Jwt, workoutId: UUID, body: FinishWorkoutRequest): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        commands.finish(
            FinishWorkoutCommand(
                userId, workoutId, body.confirmSkips, body.skipPlannedExerciseIds, body.skipPlannedSetIds,
            )
        ).valueOrThrowHttpException()
        return ResponseEntity.ok(workoutResponse(userId, workoutId))
    }

    override fun correctFinishTime(
        jwt: Jwt, workoutId: UUID, body: CorrectWorkoutFinishTimeRequest,
    ): ResponseEntity<WorkoutResponse> {
        val userId = userId(jwt)
        commands.correctFinishTime(
            CorrectWorkoutFinishTimeCommand(
                userId, workoutId, parseWorkoutInstant(body.finishedAtMs),
            )
        ).valueOrThrowHttpException()
        return ResponseEntity.ok(workoutResponse(userId, workoutId))
    }

    private fun workoutResponse(userId: String, workoutId: UUID): WorkoutResponse =
        (getWorkout.handle(GetWorkoutQuery(userId, workoutId)) ?: throw WorkoutHttpException.notFound()).toHttp()

    private fun userId(jwt: Jwt): String = requireNotNull(jwt.subject)
}

package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.*
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.*
import fitai.backend.core.application.queries.profile.GetProfileQuery
import fitai.backend.core.application.queries.profile.GetProfileQueryHandler
import fitai.backend.core.application.queries.workout.*
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component
import java.time.Instant

@Component
class WorkoutMcpTools(
    private val commands: WorkoutCommandHandler,
    private val createWorkoutCommandHandler: CreateWorkoutCommandHandler,
    private val replacePlannedExerciseHandler: ReplacePlannedExerciseHandler,
    private val changeExerciseRestHandler: ChangeExerciseRestHandler,
    private val listWorkouts: ListWorkoutsQueryHandler,
    private val getWorkout: GetWorkoutQueryHandler,
    private val getCompletionPreview: GetCompletionPreviewQueryHandler,
    private val getProfile: GetProfileQueryHandler,
) : WorkoutMcpApi {
    @McpTool(name = "list_workouts", description = "List the authenticated user's workouts.")
    override fun listWorkouts(
        @McpToolParam(description = "Filter by program UUID", required = false) programId: String?,
        @McpToolParam(
            description = "Filter by status: scheduled, in_progress, finished, or skipped; omit for all",
            required = false
        )
        status: String?,
        @McpToolParam(description = "Maximum number of workouts to return, from 1 to 100") limit: Int
    ): List<WorkoutSummaryResponse> {
        val userId = workoutUserId()
        val query = ListWorkoutsQuery(
            userId = userId,
            programId = programId?.let { parseMcpUuid(it, "program_id") },
            status = status?.let { listOf(it) },
            limit = limit.coerceIn(1, 100)
        )
        return listWorkouts.handle(query).fold(
            onSuccess = { workouts -> workouts.map { it.toListHttp() } },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(name = "get_workout", description = "Get a workout plan and recorded results.")
    override fun getWorkout(@McpToolParam(description = "UUID of the workout") workoutId: String): WorkoutResponse =
        workoutResponse(parseMcpUuid(workoutId, "workout_id"))

    @McpTool(name = "schedule_workout", description = "Schedule one workout for a calendar date in YYYY-MM-DD format.")
    override fun scheduleWorkout(
        @McpToolParam(description = "Program UUID") programId: String,
        @McpToolParam(description = "Workout title") title: String,
        @McpToolParam(description = "Calendar date in YYYY-MM-DD format") scheduledDate: String,
        @McpToolParam(
            description = "Optional initial exercise plan, including restSeconds per exercise",
            required = false
        )
        exercises: List<PlannedExerciseRequest>?
    ): WorkoutResponse {
        val userId = workoutUserId()
        val command = CreateWorkoutCommand(
            userId,
            parseMcpUuid(programId, "program_id"),
            title,
            parseWorkoutDate(scheduledDate),
            false,
            exercises.orEmpty().map { it.toCommand() },
        )

        return createWorkoutCommandHandler.create(command).fold(
            onSuccess = { workoutResponse(it) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(name = "start_unplanned_workout", description = "Start a workout now without a plan.")
    override fun startUnplannedWorkout(
        @McpToolParam(description = "Program UUID") programId: String,
        @McpToolParam(description = "Workout title") title: String
    ): WorkoutResponse {
        val userId = workoutUserId()
        val command = CreateWorkoutCommand(userId, parseMcpUuid(programId, "program_id"), title, null, true)

        return createWorkoutCommandHandler.create(command).fold(
            onSuccess = { workoutResponse(it) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(
        name = "replace_workout_plan",
        description = "Replace the complete exercise and set plan before the workout starts."
    )
    override fun replaceWorkoutPlan(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "Complete ordered replacement plan: each exercise has exerciseId (catalog UUID), optional notes, restSeconds (non-negative seconds, default 0), and sets; each set has setKind (working or warmup), minReps, maxReps, targetWeightKg, targetDurationSec, and targetDistanceM") exercises: List<PlannedExerciseRequest>
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workoutUserId()
        val command = ReplaceWorkoutPlanCommand(userId, id, exercises.map { it.toCommand() })

        return commands.replacePlan(command).fold(
            onSuccess = { workoutResponse(id) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(
        name = "change_workout_exercise_rest",
        description = "Change rest in seconds for a planned exercise before workout completion; zero disables rest."
    )
    override fun changeWorkoutExerciseRest(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Planned exercise UUID") plannedExerciseId: String,
        @McpToolParam(description = "Non-negative rest interval in seconds") restSeconds: Int
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        return changeExerciseRestHandler.handle(
            ChangeExerciseRestCommand(
                workoutUserId(),
                id,
                parseMcpUuid(plannedExerciseId, "planned_exercise_id"),
                restSeconds
            )
        ).fold(
            onSuccess = { workoutResponse(id) }, onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(
        name = "create_workout_superset",
        description = "Group at least two adjacent planned exercises with equal set counts before starting the workout."
    )
    override fun createWorkoutSuperset(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Planned exercise UUIDs, not catalog exercise IDs") plannedExerciseIds: List<String>
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val command = CreateWorkoutSupersetCommand(
            workoutUserId(),
            id,
            plannedExerciseIds.map { parseMcpUuid(it, "planned_exercise_id") })
        return commands.createSuperset(command)
            .fold(onSuccess = { workoutResponse(id) }, onFailure = { throw IllegalArgumentException(it.message) })
    }

    @McpTool(
        name = "update_workout_superset",
        description = "Replace the planned exercises in a superset before starting the workout."
    )
    override fun updateWorkoutSuperset(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Superset UUID") supersetId: String,
        @McpToolParam(description = "Adjacent planned exercise UUIDs with equal set counts") plannedExerciseIds: List<String>
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val command = UpdateWorkoutSupersetCommand(
            workoutUserId(),
            id,
            parseMcpUuid(supersetId, "superset_id"),
            plannedExerciseIds.map { parseMcpUuid(it, "planned_exercise_id") })
        return commands.updateSuperset(command)
            .fold(onSuccess = { workoutResponse(id) }, onFailure = { throw IllegalArgumentException(it.message) })
    }

    @McpTool(
        name = "remove_workout_superset",
        description = "Dissolve a planned superset while retaining its exercises."
    )
    override fun removeWorkoutSuperset(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Superset UUID") supersetId: String
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        return commands.removeSuperset(
            RemoveWorkoutSupersetCommand(
                workoutUserId(),
                id,
                parseMcpUuid(supersetId, "superset_id")
            )
        ).fold(onSuccess = { workoutResponse(id) }, onFailure = { throw IllegalArgumentException(it.message) })
    }

    @McpTool(name = "start_workout", description = "Start an existing scheduled workout and freeze its plan.")
    override fun startWorkout(@McpToolParam(description = "UUID of the workout") workoutId: String): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workoutUserId()
        val command = WorkoutByIdCommand(userId, id)

        return commands.start(command).fold(
            onSuccess = { workoutResponse(id) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(
        name = "delete_unstarted_workout",
        description = "Delete a scheduled workout. An activated program must retain one workout."
    )
    override fun deleteUnstartedWorkout(@McpToolParam(description = "UUID of the workout") workoutId: String): OperationMcpResult {
        val command = WorkoutByIdCommand(workoutUserId(), parseMcpUuid(workoutId, "workout_id"))

        return commands.delete(command).fold(
            onSuccess = { OperationMcpResult("deleted") },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(
        name = "add_workout_exercise",
        description = "Add an exercise to an in-progress workout and return its planned exercise ID."
    )
    override fun addWorkoutExercise(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Catalog exercise UUID") exerciseId: String,
        @McpToolParam(
            description = "Optional exercise notes",
            required = false
        ) notes: String?
    ): WorkoutIdResponse =
        commands.addExercise(
            AddWorkoutExerciseCommand(
                workoutUserId(),
                parseMcpUuid(workoutId, "workout_id"),
                parseMcpUuid(exerciseId, "exercise_id"),
                notes
            )
        ).fold(
            onSuccess = { WorkoutIdResponse(it) }, onFailure = { throw IllegalArgumentException(it.message) },
        )

    @McpTool(
        name = "replace_planned_workout_exercise",
        description = "Replace a planned exercise before completion if it has no recorded sets and its planned targets match the replacement."
    )
    override fun replacePlannedWorkoutExercise(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Planned exercise UUID") plannedExerciseId: String,
        @McpToolParam(description = "Replacement catalog exercise UUID") exerciseId: String,
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val command = ReplacePlannedExerciseCommand(
            workoutUserId(),
            id,
            parseMcpUuid(plannedExerciseId, "planned_exercise_id"),
            parseMcpUuid(exerciseId, "exercise_id")
        )
        return replacePlannedExerciseHandler.replacePlannedExercise(command).fold(
            onSuccess = { workoutResponse(id) }, onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(
        name = "record_planned_workout_set",
        description = "Record a set by planned exercise ID; the execution is created automatically if needed."
    )
    override fun recordPlannedWorkoutSet(
        @McpToolParam(description = "Workout UUID") workoutId: String,
        @McpToolParam(description = "Planned exercise UUID") plannedExerciseId: String,
        @McpToolParam(
            description = "Optional replacement catalog exercise UUID",
            required = false
        ) actualExerciseId: String?,
        @McpToolParam(description = "Set outcome and actual values, with optional plannedSetId") set: SetExecutionRequest
    ): SetIdMcpResult =
        commands.recordPlannedExerciseSet(
            RecordPlannedExerciseSetCommand(
                workoutUserId(),
                parseMcpUuid(workoutId, "workout_id"),
                parseMcpUuid(plannedExerciseId, "planned_exercise_id"),
                actualExerciseId?.let { parseMcpUuid(it, "actual_exercise_id") },
                set.toValues()
            )
        ).fold(
            onSuccess = { SetIdMcpResult(it) }, onFailure = { throw IllegalArgumentException(it.message) },
        )

    @McpTool(
        name = "change_selected_exercise",
        description = "Change a pending exercise selection before any set is recorded."
    )
    override fun changeSelectedExercise(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the workout exercise execution") executionId: String,
        @McpToolParam(description = "UUID of the exercise from the exercise catalog") actualExerciseId: String
    ): OperationMcpResult {
        val command = ChangeSelectedExerciseCommand(
            workoutUserId(),
            parseMcpUuid(workoutId, "workout_id"),
            parseMcpUuid(executionId, "execution_id"),
            parseMcpUuid(actualExerciseId, "actual_exercise_id"),
            null
        )

        return commands.changeSelectedExercise(command).fold(
            onSuccess = { OperationMcpResult("updated") },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(name = "update_workout_exercise_notes", description = "Update notes on an actual exercise.")
    override fun updateWorkoutExerciseNotes(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the workout exercise execution") executionId: String,
        @McpToolParam(
            description = "Exercise notes; omit or null to clear",
            required = false
        ) notes: String?
    ): OperationMcpResult {
        val command = UpdateExecutionNotesCommand(
            workoutUserId(),
            parseMcpUuid(workoutId, "workout_id"),
            parseMcpUuid(executionId, "execution_id"),
            notes
        )

        return commands.updateExecutionNotes(command).fold(
            onSuccess = { OperationMcpResult("updated") },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(
        name = "correct_skipped_workout_exercise",
        description = "Correct a skipped exercise in a finished workout."
    )
    override fun correctSkippedWorkoutExercise(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the workout exercise execution") executionId: String,
        @McpToolParam(description = "UUID of the exercise from the exercise catalog") actualExerciseId: String,
        @McpToolParam(description = "Recorded sets: each has outcome (performed or skipped), optional plannedSetId, setKind (working or warmup), reps, weightKg, durationSec, and distanceM") sets: List<SetExecutionRequest>
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workoutUserId()
        val command = CorrectSkippedExerciseCommand(
            userId,
            id,
            parseMcpUuid(executionId, "execution_id"),
            parseMcpUuid(actualExerciseId, "actual_exercise_id"),
            sets.map { it.toValues() },
            null
        )

        return commands.correctSkippedExercise(command).fold(
            onSuccess = { workoutResponse(id) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(name = "skip_workout_exercise", description = "Explicitly skip one planned exercise in a running workout.")
    override fun skipWorkoutExercise(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the planned exercise to skip") plannedExerciseId: String
    ): ExecutionIdMcpResult {
        val command = SkipPlannedExerciseCommand(
            workoutUserId(),
            parseMcpUuid(workoutId, "workout_id"),
            parseMcpUuid(plannedExerciseId, "planned_exercise_id")
        )
        return commands.skipExercise(command).fold(
            onSuccess = { ExecutionIdMcpResult(it) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(
        name = "correct_workout_set",
        description = "Correct a recorded set while preserving its plan link. For performed sets: reps requires reps and optionally weight; reps_weight requires both. duration requires duration and optionally distance; distance_duration requires both."
    )
    override fun correctWorkoutSet(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the recorded set") setId: String,
        @McpToolParam(description = "Set outcome: performed or skipped") outcome: String,
        @McpToolParam(description = "Set kind: working or warmup") setKind: String,
        @McpToolParam(
            description = "Number of repetitions, when applicable",
            required = false
        ) reps: Int?,
        @McpToolParam(
            description = "Weight in kilograms, when applicable",
            required = false
        ) weightKg: java.math.BigDecimal?,
        @McpToolParam(
            description = "Duration in seconds, when applicable",
            required = false
        ) durationSec: Int?,
        @McpToolParam(
            description = "Distance in meters, when applicable",
            required = false
        ) distanceM: java.math.BigDecimal?,
        @McpToolParam(
            description = "Set start time as Unix epoch milliseconds UTC",
            required = false
        ) startedAtMs: Long?,
        @McpToolParam(
            description = "Set finish time as Unix epoch milliseconds UTC",
            required = false
        ) finishedAtMs: Long?
    ): OperationMcpResult {
        val values = SetExecutionRequest(
            outcome,
            null,
            setKind,
            reps,
            weightKg,
            durationSec,
            distanceM,
            startedAtMs,
            finishedAtMs
        )
        val command = UpdateWorkoutSetCommand(
            workoutUserId(),
            parseMcpUuid(workoutId, "workout_id"),
            parseMcpUuid(setId, "set_id"),
            values.toValues()
        )

        return commands.updateSet(command).fold(
            onSuccess = { OperationMcpResult("updated") },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(
        name = "preview_workout_completion",
        description = "Show planned exercises and sets still awaiting a result."
    )
    override fun previewWorkoutCompletion(@McpToolParam(description = "UUID of the workout") workoutId: String): CompletionPreviewResponse =
        getCompletionPreview.handle(GetCompletionPreviewQuery(workoutUserId(), parseMcpUuid(workoutId, "workout_id")))
            ?.toHttp()
            ?: error("Workout not found")

    @McpTool(
        name = "finish_workout",
        description = "Finish a workout with exact skipped IDs from the completion preview."
    )
    override fun finishWorkout(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "Whether to confirm skipping the unresolved items from the completion preview") confirmSkips: Boolean,
        @McpToolParam(
            description = "Exact UUIDs of planned exercises to skip from the completion preview",
            required = false
        ) skipPlannedExerciseIds: List<String>?,
        @McpToolParam(
            description = "Exact UUIDs of planned sets to skip from the completion preview",
            required = false
        ) skipPlannedSetIds: List<String>?
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workoutUserId()
        val command = FinishWorkoutCommand(
            userId,
            id,
            confirmSkips,
            skipPlannedExerciseIds.orEmpty().map { parseMcpUuid(it, "skip_planned_exercise_id") },
            skipPlannedSetIds.orEmpty().map { parseMcpUuid(it, "skip_planned_set_id") })

        return commands.finish(command).fold(
            onSuccess = { workoutResponse(id) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    @McpTool(name = "correct_workout_finish_time", description = "Correct the finish time in Unix milliseconds UTC.")
    override fun correctWorkoutFinishTime(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "Finish time as Unix epoch milliseconds UTC") finishedAtMs: Long
    ): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workoutUserId()
        val command = CorrectWorkoutFinishTimeCommand(userId, id, parseWorkoutInstant(finishedAtMs))

        return commands.correctFinishTime(command).fold(
            onSuccess = { workoutResponse(id) },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }

    private fun workoutUserId(): String {
        val userId = currentMcpUserId()
        getProfile.handle(GetProfileQuery(userId)).fold(
            onSuccess = { },
            onFailure = { error("Create your profile before using workouts") },
        )
        return userId
    }

    private fun workoutResponse(id: java.util.UUID): WorkoutResponse =
        getWorkout.handle(GetWorkoutQuery(workoutUserId(), id))?.toHttp() ?: error("Workout not found")
}

private fun parseWorkoutDate(value: String): java.time.LocalDate = try {
    java.time.LocalDate.parse(value)
} catch (_: java.time.format.DateTimeParseException) {
    throw IllegalArgumentException("Date must be YYYY-MM-DD")
}

private fun parseWorkoutInstant(value: Long): Instant {
    require(value in 0..253_402_300_799_999L) { "Time must be Unix milliseconds" }
    return Instant.ofEpochMilli(value)
}

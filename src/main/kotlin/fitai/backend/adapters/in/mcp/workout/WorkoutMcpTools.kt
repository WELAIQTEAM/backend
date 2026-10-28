package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.*
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.adapters.`in`.mcp.valueOrThrowMcp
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
    private val listWorkouts: ListWorkoutsQueryHandler,
    private val getWorkout: GetWorkoutQueryHandler,
    private val getCompletionPreview: GetCompletionPreviewQueryHandler,
    private val getProfile: GetProfileQueryHandler,
) : WorkoutMcpApi {
    @McpTool(name = "list_workouts", description = "List the authenticated user's workouts.")
    override fun listWorkouts(@McpToolParam(required = false) status: String?, @McpToolParam(description = "Maximum 100 results") limit: Int): List<WorkoutSummaryResponse> {
        val userId = workoutUserId()
        return listWorkouts.handle(ListWorkoutsQuery(userId = userId, status = status, limit = limit.coerceIn(1, 100))).valueOrThrowMcp().map { it.toHttp() }
    }

    @McpTool(name = "get_workout", description = "Get a workout plan and recorded results.")
    override fun getWorkout(@McpToolParam workoutId: String): WorkoutResponse = workoutResponse(parseMcpUuid(workoutId, "workout_id"))

    @McpTool(name = "schedule_workout", description = "Schedule one workout for a calendar date in YYYY-MM-DD format.")
    override fun scheduleWorkout(title: String, scheduledDate: String): WorkoutResponse {
        val userId = workoutUserId()
        val id = createWorkoutCommandHandler.create(CreateWorkoutCommand(userId, title, parseWorkoutDate(scheduledDate), false)).valueOrThrowMcp()
        return workoutResponse(id)
    }

    @McpTool(name = "start_unplanned_workout", description = "Start a workout now without a plan.")
    override fun startUnplannedWorkout(title: String): WorkoutResponse {
        val userId = workoutUserId()
        val id = createWorkoutCommandHandler.create(CreateWorkoutCommand(userId, title, null, true)).valueOrThrowMcp()
        return workoutResponse(id)
    }

    @McpTool(name = "replace_workout_plan", description = "Replace the complete exercise and set plan before the workout starts.")
    override fun replaceWorkoutPlan(workoutId: String, exercises: List<PlannedExerciseRequest>): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workoutUserId()
        commands.replacePlan(ReplaceWorkoutPlanCommand(userId, id, exercises.map { it.toCommand() })).valueOrThrowMcp()
        return workoutResponse(id)
    }

    @McpTool(name = "start_workout", description = "Start an existing scheduled workout and freeze its plan.")
    override fun startWorkout(workoutId: String): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workoutUserId()
        commands.start(WorkoutByIdCommand(userId, id)).valueOrThrowMcp()
        return workoutResponse(id)
    }

    @McpTool(name = "delete_unstarted_workout", description = "Delete an unstarted or empty unplanned workout.")
    override fun deleteUnstartedWorkout(workoutId: String): OperationMcpResult {
        commands.delete(WorkoutByIdCommand(workoutUserId(), parseMcpUuid(workoutId, "workout_id"))).valueOrThrowMcp()
        return OperationMcpResult("deleted")
    }

    @McpTool(name = "select_workout_exercise", description = "Select a planned, replacement, or added exercise as pending.")
    override fun selectWorkoutExercise(workoutId: String, actualExerciseId: String, plannedExerciseId: String?): ExecutionIdMcpResult {
        val id = commands.selectExercise(SelectWorkoutExerciseCommand(
            workoutUserId(), parseMcpUuid(workoutId, "workout_id"), parseMcpUuid(actualExerciseId, "actual_exercise_id"), plannedExerciseId?.let { parseMcpUuid(it, "planned_exercise_id") }, null,
        )).valueOrThrowMcp()
        return ExecutionIdMcpResult(id)
    }

    @McpTool(name = "change_selected_exercise", description = "Change a pending exercise selection before any set is recorded.")
    override fun changeSelectedExercise(workoutId: String, executionId: String, actualExerciseId: String): OperationMcpResult {
        commands.changeSelectedExercise(ChangeSelectedExerciseCommand(workoutUserId(), parseMcpUuid(workoutId, "workout_id"), parseMcpUuid(executionId, "execution_id"), parseMcpUuid(actualExerciseId, "actual_exercise_id"), null)).valueOrThrowMcp()
        return OperationMcpResult("updated")
    }

    @McpTool(name = "update_workout_exercise_notes", description = "Update notes on an actual exercise.")
    override fun updateWorkoutExerciseNotes(workoutId: String, executionId: String, notes: String?): OperationMcpResult {
        commands.updateExecutionNotes(UpdateExecutionNotesCommand(workoutUserId(), parseMcpUuid(workoutId, "workout_id"), parseMcpUuid(executionId, "execution_id"), notes)).valueOrThrowMcp()
        return OperationMcpResult("updated")
    }

    @McpTool(name = "correct_skipped_workout_exercise", description = "Correct a skipped exercise in a finished workout.")
    override fun correctSkippedWorkoutExercise(workoutId: String, executionId: String, actualExerciseId: String, sets: List<SetExecutionRequest>): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workoutUserId()
        commands.correctSkippedExercise(CorrectSkippedExerciseCommand(userId, id, parseMcpUuid(executionId, "execution_id"), parseMcpUuid(actualExerciseId, "actual_exercise_id"), sets.map { it.toValues() }, null)).valueOrThrowMcp()
        return workoutResponse(id)
    }

    @McpTool(name = "skip_workout_exercise", description = "Explicitly skip one planned exercise in a running workout.")
    override fun skipWorkoutExercise(workoutId: String, plannedExerciseId: String): ExecutionIdMcpResult = ExecutionIdMcpResult(
        commands.skipExercise(SkipPlannedExerciseCommand(workoutUserId(), parseMcpUuid(workoutId, "workout_id"), parseMcpUuid(plannedExerciseId, "planned_exercise_id"))).valueOrThrowMcp(),
    )

    @McpTool(name = "record_workout_set", description = "Record a performed or skipped set.")
    override fun recordWorkoutSet(workoutId: String, exerciseExecutionId: String, outcome: String, plannedSetId: String?, setKind: String, reps: Int?, weightKg: java.math.BigDecimal?, durationSec: Int?, distanceM: java.math.BigDecimal?): SetIdMcpResult {
        val values = SetExecutionRequest(outcome, plannedSetId?.let { parseMcpUuid(it, "planned_set_id") }, setKind, reps, weightKg, durationSec, distanceM)
        return SetIdMcpResult(commands.recordSet(RecordWorkoutSetCommand(workoutUserId(), parseMcpUuid(workoutId, "workout_id"), parseMcpUuid(exerciseExecutionId, "exercise_execution_id"), values.toValues())).valueOrThrowMcp())
    }

    @McpTool(name = "correct_workout_set", description = "Correct a recorded set while preserving its plan link.")
    override fun correctWorkoutSet(workoutId: String, setId: String, outcome: String, setKind: String, reps: Int?, weightKg: java.math.BigDecimal?, durationSec: Int?, distanceM: java.math.BigDecimal?): OperationMcpResult {
        val values = SetExecutionRequest(outcome, null, setKind, reps, weightKg, durationSec, distanceM)
        commands.updateSet(UpdateWorkoutSetCommand(workoutUserId(), parseMcpUuid(workoutId, "workout_id"), parseMcpUuid(setId, "set_id"), values.toValues())).valueOrThrowMcp()
        return OperationMcpResult("updated")
    }

    @McpTool(name = "preview_workout_completion", description = "Show planned exercises and sets still awaiting a result.")
    override fun previewWorkoutCompletion(workoutId: String): CompletionPreviewResponse = getCompletionPreview.handle(GetCompletionPreviewQuery(workoutUserId(), parseMcpUuid(workoutId, "workout_id")))?.toHttp()
        ?: error("Workout not found")

    @McpTool(name = "finish_workout", description = "Finish a workout with exact skipped IDs from the completion preview.")
    override fun finishWorkout(workoutId: String, confirmSkips: Boolean, skipPlannedExerciseIds: List<String>?, skipPlannedSetIds: List<String>?): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workoutUserId()
        commands.finish(FinishWorkoutCommand(userId, id, confirmSkips, skipPlannedExerciseIds.orEmpty().map { parseMcpUuid(it, "skip_planned_exercise_id") }, skipPlannedSetIds.orEmpty().map { parseMcpUuid(it, "skip_planned_set_id") })).valueOrThrowMcp()
        return workoutResponse(id)
    }

    @McpTool(name = "correct_workout_finish_time", description = "Correct the finish time in Unix milliseconds UTC.")
    override fun correctWorkoutFinishTime(workoutId: String, finishedAtMs: Long): WorkoutResponse {
        val id = parseMcpUuid(workoutId, "workout_id")
        val userId = workoutUserId()
        commands.correctFinishTime(CorrectWorkoutFinishTimeCommand(userId, id, parseWorkoutInstant(finishedAtMs))).valueOrThrowMcp()
        return workoutResponse(id)
    }

    private fun workoutUserId(): String {
        val userId = currentMcpUserId()
        getProfile.handle(GetProfileQuery(userId)).fold(
            onSuccess = { },
            onFailure = { error("Create your profile before using workouts") },
        )
        return userId
    }

    private fun workoutResponse(id: java.util.UUID): WorkoutResponse = getWorkout.handle(GetWorkoutQuery(workoutUserId(), id))?.toHttp() ?: error("Workout not found")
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

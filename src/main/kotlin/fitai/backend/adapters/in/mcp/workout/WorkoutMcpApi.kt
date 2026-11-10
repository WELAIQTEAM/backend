package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.*
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam

interface WorkoutMcpApi {
    @McpTool(name = "list_workouts", description = "List the authenticated user's workouts.")
    fun listWorkouts(
        @McpToolParam(description = "Filter by status: scheduled, in_progress, or finished; omit for all", required = false) status: String?,
        @McpToolParam(description = "Maximum number of workouts to return, from 1 to 100") limit: Int,
    ): List<WorkoutSummaryResponse>

    @McpTool(name = "get_workout", description = "Get a workout plan and recorded results.")
    fun getWorkout(@McpToolParam(description = "UUID of the workout") workoutId: String): WorkoutResponse

    @McpTool(name = "schedule_workout", description = "Schedule one workout for a calendar date in YYYY-MM-DD format.")
    fun scheduleWorkout(
        @McpToolParam(description = "Workout title") title: String,
        @McpToolParam(description = "Calendar date in YYYY-MM-DD format") scheduledDate: String,
    ): WorkoutResponse

    @McpTool(name = "start_unplanned_workout", description = "Start a workout now without a plan.")
    fun startUnplannedWorkout(@McpToolParam(description = "Workout title") title: String): WorkoutResponse

    @McpTool(
        name = "replace_workout_plan",
        description = "Replace the complete exercise and set plan before the workout starts."
    )
    fun replaceWorkoutPlan(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "Complete ordered replacement plan: each exercise has exerciseId (catalog UUID), optional notes, and sets; each set has setKind (working or warmup), minReps, maxReps, targetWeightKg, targetDurationSec, and targetDistanceM") exercises: List<PlannedExerciseRequest>,
    ): WorkoutResponse

    @McpTool(name = "create_workout_superset", description = "Group at least two adjacent planned exercises with equal set counts before starting the workout.")
    fun createWorkoutSuperset(@McpToolParam(description = "Workout UUID") workoutId: String, @McpToolParam(description = "Planned exercise UUIDs, not catalog exercise IDs") plannedExerciseIds: List<String>): WorkoutResponse

    @McpTool(name = "update_workout_superset", description = "Replace the planned exercises in a superset before starting the workout.")
    fun updateWorkoutSuperset(@McpToolParam(description = "Workout UUID") workoutId: String, @McpToolParam(description = "Superset UUID") supersetId: String, @McpToolParam(description = "Adjacent planned exercise UUIDs with equal set counts") plannedExerciseIds: List<String>): WorkoutResponse

    @McpTool(name = "remove_workout_superset", description = "Dissolve a planned superset while retaining its exercises.")
    fun removeWorkoutSuperset(@McpToolParam(description = "Workout UUID") workoutId: String, @McpToolParam(description = "Superset UUID") supersetId: String): WorkoutResponse

    @McpTool(name = "start_workout", description = "Start an existing scheduled workout and freeze its plan.")
    fun startWorkout(@McpToolParam(description = "UUID of the workout") workoutId: String): WorkoutResponse

    @McpTool(name = "delete_unstarted_workout", description = "Delete an unstarted or empty unplanned workout.")
    fun deleteUnstartedWorkout(@McpToolParam(description = "UUID of the workout") workoutId: String): OperationMcpResult

    @McpTool(name = "add_workout_exercise", description = "Add an exercise to an in-progress workout and return its planned exercise ID.")
    fun addWorkoutExercise(@McpToolParam(description = "Workout UUID") workoutId: String, @McpToolParam(description = "Catalog exercise UUID") exerciseId: String, @McpToolParam(description = "Optional exercise notes", required = false) notes: String?): WorkoutIdResponse

    @McpTool(name = "record_planned_workout_set", description = "Record a set by planned exercise ID; the execution is created automatically if needed.")
    fun recordPlannedWorkoutSet(@McpToolParam(description = "Workout UUID") workoutId: String, @McpToolParam(description = "Planned exercise UUID") plannedExerciseId: String, @McpToolParam(description = "Optional replacement catalog exercise UUID", required = false) actualExerciseId: String?, @McpToolParam(description = "Set outcome and actual values, with optional plannedSetId") set: SetExecutionRequest): SetIdMcpResult

    @McpTool(
        name = "select_workout_exercise",
        description = "Select a planned, replacement, or added exercise as pending."
    )
    fun selectWorkoutExercise(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the exercise from the exercise catalog") actualExerciseId: String,
        @McpToolParam(description = "UUID of the planned exercise; omit for an exercise added outside the plan", required = false) plannedExerciseId: String?
    ): ExecutionIdMcpResult

    @McpTool(
        name = "change_selected_exercise",
        description = "Change a pending exercise selection before any set is recorded."
    )
    fun changeSelectedExercise(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the workout exercise execution") executionId: String,
        @McpToolParam(description = "UUID of the exercise from the exercise catalog") actualExerciseId: String,
    ): OperationMcpResult

    @McpTool(name = "update_workout_exercise_notes", description = "Update notes on an actual exercise.")
    fun updateWorkoutExerciseNotes(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the workout exercise execution") executionId: String,
        @McpToolParam(description = "Exercise notes; omit or null to clear", required = false) notes: String?,
    ): OperationMcpResult

    @McpTool(
        name = "correct_skipped_workout_exercise",
        description = "Correct a skipped exercise in a finished workout."
    )
    fun correctSkippedWorkoutExercise(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the workout exercise execution") executionId: String,
        @McpToolParam(description = "UUID of the exercise from the exercise catalog") actualExerciseId: String,
        @McpToolParam(description = "Recorded sets: each has outcome (performed or skipped), optional plannedSetId, setKind (working or warmup), reps, weightKg, durationSec, and distanceM") sets: List<SetExecutionRequest>
    ): WorkoutResponse

    @McpTool(name = "skip_workout_exercise", description = "Explicitly skip one planned exercise in a running workout.")
    fun skipWorkoutExercise(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the planned exercise to skip") plannedExerciseId: String,
    ): ExecutionIdMcpResult

    @McpTool(name = "record_workout_set", description = "Record a performed or skipped set. For performed sets: reps requires reps and optionally weight; reps_weight requires both. duration requires duration and optionally distance; distance_duration requires both.")
    fun recordWorkoutSet(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the workout exercise execution") exerciseExecutionId: String,
        @McpToolParam(description = "Set outcome: performed or skipped") outcome: String,
        @McpToolParam(description = "UUID of the planned set; omit for an extra set", required = false) plannedSetId: String?,
        @McpToolParam(description = "Set kind: working or warmup") setKind: String,
        @McpToolParam(description = "Number of repetitions, when applicable", required = false) reps: Int?,
        @McpToolParam(description = "Weight in kilograms, when applicable", required = false) weightKg: java.math.BigDecimal?,
        @McpToolParam(description = "Duration in seconds, when applicable", required = false) durationSec: Int?,
        @McpToolParam(description = "Distance in meters, when applicable", required = false) distanceM: java.math.BigDecimal?,
        @McpToolParam(description = "Set start time as Unix epoch milliseconds UTC", required = false) startedAtMs: Long?,
        @McpToolParam(description = "Set finish time as Unix epoch milliseconds UTC", required = false) finishedAtMs: Long?
    ): SetIdMcpResult

    @McpTool(name = "correct_workout_set", description = "Correct a recorded set while preserving its plan link. For performed sets: reps requires reps and optionally weight; reps_weight requires both. duration requires duration and optionally distance; distance_duration requires both.")
    fun correctWorkoutSet(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the recorded set") setId: String,
        @McpToolParam(description = "Set outcome: performed or skipped") outcome: String,
        @McpToolParam(description = "Set kind: working or warmup") setKind: String,
        @McpToolParam(description = "Number of repetitions, when applicable", required = false) reps: Int?,
        @McpToolParam(description = "Weight in kilograms, when applicable", required = false) weightKg: java.math.BigDecimal?,
        @McpToolParam(description = "Duration in seconds, when applicable", required = false) durationSec: Int?,
        @McpToolParam(description = "Distance in meters, when applicable", required = false) distanceM: java.math.BigDecimal?,
        @McpToolParam(description = "Set start time as Unix epoch milliseconds UTC", required = false) startedAtMs: Long?,
        @McpToolParam(description = "Set finish time as Unix epoch milliseconds UTC", required = false) finishedAtMs: Long?
    ): OperationMcpResult

    @McpTool(
        name = "preview_workout_completion",
        description = "Show planned exercises and sets still awaiting a result."
    )
    fun previewWorkoutCompletion(@McpToolParam(description = "UUID of the workout") workoutId: String): CompletionPreviewResponse

    @McpTool(
        name = "finish_workout",
        description = "Finish a workout with exact skipped IDs from the completion preview."
    )
    fun finishWorkout(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "Whether to confirm skipping the unresolved items from the completion preview") confirmSkips: Boolean,
        @McpToolParam(description = "Exact UUIDs of planned exercises to skip from the completion preview", required = false) skipPlannedExerciseIds: List<String>?,
        @McpToolParam(description = "Exact UUIDs of planned sets to skip from the completion preview", required = false) skipPlannedSetIds: List<String>?
    ): WorkoutResponse

    @McpTool(name = "correct_workout_finish_time", description = "Correct the finish time in Unix milliseconds UTC.")
    fun correctWorkoutFinishTime(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "Finish time as Unix epoch milliseconds UTC") finishedAtMs: Long,
    ): WorkoutResponse
}

data class OperationMcpResult(val status: String)
data class ExecutionIdMcpResult(val executionId: java.util.UUID)
data class SetIdMcpResult(val setId: java.util.UUID)

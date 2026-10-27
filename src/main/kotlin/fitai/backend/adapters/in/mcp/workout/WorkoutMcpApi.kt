package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.*
import org.springframework.ai.mcp.annotation.McpTool

interface WorkoutMcpApi {
    @McpTool(name = "list_workouts", description = "List the authenticated user's workouts.")
    fun listWorkouts(status: String?, limit: Int): List<WorkoutSummaryResponse>
    @McpTool(name = "get_workout", description = "Get a workout plan and recorded results.")
    fun getWorkout(workoutId: String): WorkoutResponse
    @McpTool(name = "schedule_workout", description = "Schedule one workout for a calendar date in YYYY-MM-DD format.")
    fun scheduleWorkout(title: String, scheduledDate: String): WorkoutResponse
    @McpTool(name = "start_unplanned_workout", description = "Start a workout now without a plan.")
    fun startUnplannedWorkout(title: String): WorkoutResponse
    @McpTool(name = "replace_workout_plan", description = "Replace the complete exercise and set plan before the workout starts.")
    fun replaceWorkoutPlan(workoutId: String, exercises: List<PlannedExerciseRequest>): WorkoutResponse
    @McpTool(name = "start_workout", description = "Start an existing scheduled workout and freeze its plan.")
    fun startWorkout(workoutId: String): WorkoutResponse
    @McpTool(name = "delete_unstarted_workout", description = "Delete an unstarted or empty unplanned workout.")
    fun deleteUnstartedWorkout(workoutId: String): OperationMcpResult
    @McpTool(name = "select_workout_exercise", description = "Select a planned, replacement, or added exercise as pending.")
    fun selectWorkoutExercise(workoutId: String, actualExerciseId: String, plannedExerciseId: String?): ExecutionIdMcpResult
    @McpTool(name = "change_selected_exercise", description = "Change a pending exercise selection before any set is recorded.")
    fun changeSelectedExercise(workoutId: String, executionId: String, actualExerciseId: String): OperationMcpResult
    @McpTool(name = "update_workout_exercise_notes", description = "Update notes on an actual exercise.")
    fun updateWorkoutExerciseNotes(workoutId: String, executionId: String, notes: String?): OperationMcpResult
    @McpTool(name = "correct_skipped_workout_exercise", description = "Correct a skipped exercise in a finished workout.")
    fun correctSkippedWorkoutExercise(workoutId: String, executionId: String, actualExerciseId: String, sets: List<SetExecutionRequest>): WorkoutResponse
    @McpTool(name = "skip_workout_exercise", description = "Explicitly skip one planned exercise in a running workout.")
    fun skipWorkoutExercise(workoutId: String, plannedExerciseId: String): ExecutionIdMcpResult
    @McpTool(name = "record_workout_set", description = "Record a performed or skipped set.")
    fun recordWorkoutSet(workoutId: String, exerciseExecutionId: String, outcome: String, plannedSetId: String?, setKind: String, reps: Int?, weightKg: java.math.BigDecimal?, durationSec: Int?, distanceM: java.math.BigDecimal?): SetIdMcpResult
    @McpTool(name = "correct_workout_set", description = "Correct a recorded set while preserving its plan link.")
    fun correctWorkoutSet(workoutId: String, setId: String, outcome: String, setKind: String, reps: Int?, weightKg: java.math.BigDecimal?, durationSec: Int?, distanceM: java.math.BigDecimal?): OperationMcpResult
    @McpTool(name = "preview_workout_completion", description = "Show planned exercises and sets still awaiting a result.")
    fun previewWorkoutCompletion(workoutId: String): CompletionPreviewResponse
    @McpTool(name = "finish_workout", description = "Finish a workout with exact skipped IDs from the completion preview.")
    fun finishWorkout(workoutId: String, confirmSkips: Boolean, skipPlannedExerciseIds: List<String>?, skipPlannedSetIds: List<String>?): WorkoutResponse
    @McpTool(name = "correct_workout_finish_time", description = "Correct the finish time in Unix milliseconds UTC.")
    fun correctWorkoutFinishTime(workoutId: String, finishedAtMs: Long): WorkoutResponse
}

data class OperationMcpResult(val status: String)
data class ExecutionIdMcpResult(val executionId: java.util.UUID)
data class SetIdMcpResult(val setId: java.util.UUID)

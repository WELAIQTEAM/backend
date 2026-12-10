package fitai.backend.adapters.`in`.http.workout

import fitai.backend.adapters.`in`.http.ErrorResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.ExampleObject
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.*
import java.util.UUID

/** HTTP contract. Spring MVC and springdoc inherit these annotations on the implementation. */
@Tag(name = "Workouts")
@RequestMapping("/api/v1/workouts")
interface WorkoutApi {
    @Operation(summary = "List workouts")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Workouts", content = [Content(array = ArraySchema(schema = Schema(implementation = WorkoutResponse::class)))]),
        ApiResponse(responseCode = "422", description = "Invalid query", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @GetMapping
    fun list(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @Parameter(description = "Filter by one or more statuses: scheduled, in_progress, finished, skipped. Repeat the parameter for multiple statuses; omit for all.", example = "scheduled")
        @RequestParam(name = "status", required = false) status: List<String>?,
        @RequestParam(name = "limit", defaultValue = "50") limit: Int,
        @RequestParam(name = "offset", defaultValue = "0") offset: Int,
        @RequestParam(name = "program_id", required = false) programId: UUID?,
        @Parameter(description = "Order by scheduled date, with undated workouts last", schema = Schema(allowableValues = ["scheduledAt:asc", "scheduledAt:desc"]))
        @RequestParam(name = "sort", defaultValue = "scheduledAt:asc") sort: String,
        @Parameter(description = "Earliest scheduled date, inclusive", schema = Schema(type = "string", format = "date"))
        @RequestParam(name = "scheduled_from", required = false) scheduledFrom: String?,
        @Parameter(description = "Latest scheduled date, inclusive", schema = Schema(type = "string", format = "date"))
        @RequestParam(name = "scheduled_to", required = false) scheduledTo: String?,
    ): ResponseEntity<*>

    @Operation(summary = "Start a workout from a template", description = "Optional replacements, exercise_order, dissolve_superset_ids and detach_template_exercise_ids apply to this workout. Replay the same start with the same user-scoped UUID key to retrieve the workout, including after completion.")
    @ApiResponses(value = [
        ApiResponse(responseCode = "404", description = "Template, exercise or previously discarded workout not found", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "201", description = "Created workout", content = [Content(schema = Schema(implementation = WorkoutResponse::class))]),
        ApiResponse(responseCode = "409", description = "Key reused with different input, program state, missing profile or another workout in progress", content = [Content(
            schema = Schema(implementation = ErrorResponse::class),
            examples = [ExampleObject(name = "Active workout", value = """{"code":"workout.already_in_progress","detail":"Finish the current workout before starting another one","meta":{"workoutId":"a5b3e6d8-50c5-4a77-85af-0c8b59d8012c"}}""")],
        )]),
        ApiResponse(responseCode = "422", description = "Invalid workout", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @PostMapping
    fun create(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @RequestHeader(name = "Idempotency-Key", required = false) key: UUID?,
        @RequestBody body: CreateWorkoutRequest,
    ): ResponseEntity<*>

    @Operation(summary = "Get a workout")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Workout", content = [Content(schema = Schema(implementation = WorkoutResponse::class))]),
        ApiResponse(responseCode = "404", description = "Workout not found", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @GetMapping("/{workoutId}")
    fun get(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID): ResponseEntity<*>

    @Operation(summary = "Update workout metadata")
    @PutMapping("/{workoutId}")
    fun updateMetadata(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
        @RequestBody body: UpdateWorkoutRequest,
    ): ResponseEntity<WorkoutResponse>

    @Operation(summary = "Discard a workout in any status", description = "Removes the session, its results and progress. The template remains available.")
    @ApiResponses(value = [
        ApiResponse(responseCode = "204", description = "Workout discarded"),
        ApiResponse(responseCode = "404", description = "Workout missing or inaccessible", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "409", description = "Profile required", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @DeleteMapping("/{workoutId}")
    fun delete(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID): ResponseEntity<*>

    @Operation(summary = "Replace the workout plan")
    @PutMapping("/{workoutId}/plan")
    fun replacePlan(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
        @RequestBody body: ReplaceWorkoutPlanRequest,
    ): ResponseEntity<WorkoutResponse>

    @Operation(summary = "Change rest for a planned exercise", description = "Available before and during a workout, including for any superset member. Zero disables rest.")
    @PutMapping("/{workoutId}/planned-exercises/{plannedExerciseId}/rest")
    fun changePlannedExerciseRest(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID, @PathVariable plannedExerciseId: UUID, @RequestBody body: UpdateExerciseRestRequest): ResponseEntity<WorkoutResponse>

    @Operation(summary = "Reorder planned exercises without changing their identities", description = "Provide every planned exercise ID exactly once in the desired order. Superset exercises must remain together, but can be reordered within the superset. Available before and during a workout.")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Workout with reordered exercises", content = [Content(schema = Schema(implementation = WorkoutResponse::class))]),
        ApiResponse(responseCode = "404", description = "Workout not found", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "409", description = "Workout is finished", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "422", description = "Invalid order or split superset", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @PutMapping("/{workoutId}/exercise-order")
    fun reorderExercises(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID, @RequestBody body: ReorderWorkoutExercisesRequest): ResponseEntity<WorkoutResponse>

    @Operation(summary = "Create a planned superset before the workout starts")
    @PostMapping("/{workoutId}/supersets")
    fun createSuperset(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID, @RequestBody body: SupersetRequest): ResponseEntity<WorkoutResponse>

    @Operation(summary = "Replace the exercises in a planned superset")
    @PutMapping("/{workoutId}/supersets/{supersetId}")
    fun updateSuperset(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID, @PathVariable supersetId: UUID, @RequestBody body: SupersetRequest): ResponseEntity<WorkoutResponse>

    @Operation(summary = "Dissolve a planned superset and keep its exercises")
    @DeleteMapping("/{workoutId}/supersets/{supersetId}")
    fun removeSuperset(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID, @PathVariable supersetId: UUID): ResponseEntity<WorkoutResponse>

    @Operation(summary = "Add an exercise to an in-progress workout")
    @PostMapping("/{workoutId}/planned-exercises")
    fun addExercise(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID, @RequestBody body: AddWorkoutExerciseRequest): ResponseEntity<WorkoutIdResponse>

    @Operation(summary = "Remove a planned exercise", description = "Available in any workout status if the exercise has no performed sets. Associated selections and skipped results are removed; a superset with fewer than two exercises is dissolved.")
    @ApiResponses(value = [
        ApiResponse(responseCode = "204", description = "Exercise removed"),
        ApiResponse(responseCode = "404", description = "Workout or planned exercise not found", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "409", description = "Exercise has performed sets", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @DeleteMapping("/{workoutId}/planned-exercises/{plannedExerciseId}")
    fun removePlannedExercise(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID, @PathVariable plannedExerciseId: UUID): ResponseEntity<Void>

    @Operation(summary = "Replace a planned exercise", description = "Available before or during a workout when the exercise has no recorded sets. Existing planned targets must match the replacement exercise's measurement type.")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Updated workout", content = [Content(schema = Schema(implementation = WorkoutResponse::class))]),
        ApiResponse(responseCode = "404", description = "Workout or exercise not found", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "409", description = "Workout is finished or exercise has recorded sets", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
        ApiResponse(responseCode = "422", description = "Planned targets do not match the replacement", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @PutMapping("/{workoutId}/planned-exercises/{plannedExerciseId}")
    fun replacePlannedExercise(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID, @PathVariable plannedExerciseId: UUID, @RequestBody body: ReplacePlannedExerciseRequest): ResponseEntity<WorkoutResponse>

    @Operation(summary = "Record a planned or extra set, creating the execution if needed", description = "Use planned_set_id for a planned set or omit it for an extra set. A selected replacement exercise can use the original planned set IDs.")
    @PostMapping("/{workoutId}/planned-exercises/{plannedExerciseId}/sets")
    fun recordPlannedExerciseSet(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID, @PathVariable plannedExerciseId: UUID, @RequestBody body: RecordPlannedExerciseSetRequest): ResponseEntity<WorkoutIdResponse>

    @Operation(summary = "Change a selected exercise")
    @PatchMapping("/{workoutId}/exercise-executions/{executionId}")
    fun changeSelectedExercise(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
        @PathVariable executionId: UUID, @RequestBody body: ChangeSelectedExerciseRequest,
    ): ResponseEntity<WorkoutIdResponse>

    @Operation(summary = "Update exercise execution notes")
    @PutMapping("/{workoutId}/exercise-executions/{executionId}/notes")
    fun updateExecutionNotes(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
        @PathVariable executionId: UUID, @RequestBody body: UpdateExecutionNotesRequest,
    ): ResponseEntity<WorkoutIdResponse>

    @Operation(summary = "Cancel a pending exercise selection")
    @DeleteMapping("/{workoutId}/exercise-executions/{executionId}")
    fun cancelExerciseSelection(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
        @PathVariable executionId: UUID,
    ): ResponseEntity<Void>

    @Operation(summary = "Correct a skipped exercise after completion")
    @PostMapping("/{workoutId}/exercise-executions/{executionId}/correct-skip")
    fun correctSkippedExercise(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
        @PathVariable executionId: UUID, @RequestBody body: CorrectSkippedExerciseRequest,
    ): ResponseEntity<WorkoutResponse>

    @Operation(summary = "Skip a planned exercise")
    @PostMapping("/{workoutId}/planned-exercises/{plannedExerciseId}/skip")
    fun skipExercise(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
        @PathVariable plannedExerciseId: UUID,
    ): ResponseEntity<WorkoutIdResponse>

    @Operation(summary = "Update a recorded set")
    @PutMapping("/{workoutId}/set-executions/{setId}")
    fun updateSet(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
        @PathVariable setId: UUID, @RequestBody body: SetExecutionRequest,
    ): ResponseEntity<WorkoutIdResponse>

    @Operation(summary = "Delete a recorded set")
    @DeleteMapping("/{workoutId}/set-executions/{setId}")
    fun deleteSet(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
        @PathVariable setId: UUID,
    ): ResponseEntity<Void>

    @Operation(summary = "Preview remaining planned exercises and sets")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Completion preview", content = [Content(schema = Schema(implementation = CompletionPreviewResponse::class))]),
        ApiResponse(responseCode = "404", description = "Workout not found", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @GetMapping("/{workoutId}/completion-preview")
    fun completionPreview(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
    ): ResponseEntity<*>

    @Operation(summary = "Finish a workout")
    @PostMapping("/{workoutId}/finish")
    fun finish(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
        @RequestBody body: FinishWorkoutRequest,
    ): ResponseEntity<WorkoutResponse>

    @Operation(summary = "Correct workout finish time")
    @PutMapping("/{workoutId}/finish-time")
    fun correctFinishTime(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt, @PathVariable workoutId: UUID,
        @RequestBody body: CorrectWorkoutFinishTimeRequest,
    ): ResponseEntity<WorkoutResponse>
}

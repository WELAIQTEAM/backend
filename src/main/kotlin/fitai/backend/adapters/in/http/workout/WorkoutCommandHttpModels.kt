package fitai.backend.adapters.`in`.http.workout

import com.fasterxml.jackson.annotation.JsonSetter
import com.fasterxml.jackson.annotation.Nulls
import io.swagger.v3.oas.annotations.media.Schema

import fitai.backend.core.domain.model.workout.Workout.Companion.MAX_TITLE_LENGTH
import fitai.backend.core.application.commands.workout.PlannedExerciseCommand
import fitai.backend.core.domain.model.workout.PlannedSetDraft
import fitai.backend.core.domain.model.workout.SetKind
import fitai.backend.core.domain.model.workout.SetOutcome
import fitai.backend.core.domain.model.workout.SetValues
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.UUID

data class CreateWorkoutRequest(
    val templateId: UUID,
    @param:JsonSetter(contentNulls = Nulls.FAIL)
    val replacements: List<StartExerciseReplacementRequest> = emptyList(),
    @field:Schema(description = "All template exercise entry IDs in desired order, each exactly once")
    @param:JsonSetter(contentNulls = Nulls.FAIL)
    val exerciseOrder: List<UUID>? = null,
    @field:Schema(description = "Distinct superset IDs from the template preview to dissolve for this workout")
    @param:JsonSetter(contentNulls = Nulls.FAIL)
    val dissolveSupersetIds: List<UUID> = emptyList(),
    @field:Schema(description = "Template exercise entry IDs to detach. A group with one remaining member dissolves.")
    @param:JsonSetter(contentNulls = Nulls.FAIL)
    val detachTemplateExerciseIds: List<UUID> = emptyList(),
)

data class StartExerciseReplacementRequest(val templateExerciseId: UUID, val exerciseId: UUID)

data class UpdateWorkoutRequest(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Workout title, 1 to $MAX_TITLE_LENGTH characters after trimming whitespace") val title: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val scheduledDate: String,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val notes: String? = null,
)

data class PlannedSetRequest(
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val setKind: String = "working",
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val minReps: Int? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val maxReps: Int? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val targetWeightKg: BigDecimal? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val targetDurationSec: Int? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val targetDistanceM: BigDecimal? = null,
) {
    fun toDraft() = PlannedSetDraft(
        parseKind(setKind), minReps, maxReps, targetWeightKg, targetDurationSec, targetDistanceM,
    )
}

data class PlannedExerciseRequest(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val exerciseId: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val notes: String? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val sets: List<PlannedSetRequest> = emptyList(),
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "0", defaultValue = "0") val restSeconds: Int = 0,
) {
    fun toCommand() = PlannedExerciseCommand(exerciseId, notes, sets.map { it.toDraft() }, restSeconds)
}

data class UpdateExerciseRestRequest(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") val restSeconds: Int?)

data class ReplaceWorkoutPlanRequest(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val exercises: List<PlannedExerciseRequest>)
data class ReplacePlannedExerciseRequest(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val exerciseId: UUID)
data class ReorderWorkoutExercisesRequest(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val plannedExerciseIds: List<UUID>)
data class ChangeSelectedExerciseRequest(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val actualExerciseId: UUID, @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val notes: String? = null)
data class UpdateExecutionNotesRequest(@field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val notes: String? = null)
data class SetExecutionRequest(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val outcome: String,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val plannedSetId: UUID? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val setKind: String = "working",
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val reps: Int? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val weightKg: BigDecimal? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val durationSec: Int? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val distanceM: BigDecimal? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val startedAtMs: Long? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val finishedAtMs: Long? = null,
) {
    fun toValues() = SetValues(
        parseOutcome(outcome), plannedSetId, parseKind(setKind), reps, weightKg, durationSec, distanceM,
        startedAtMs?.let(Instant::ofEpochMilli), finishedAtMs?.let(Instant::ofEpochMilli),
    )
}

data class FinishWorkoutRequest(
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val confirmSkips: Boolean = false,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val skipPlannedExerciseIds: List<UUID> = emptyList(),
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val skipPlannedSetIds: List<UUID> = emptyList(),
)
data class CorrectWorkoutFinishTimeRequest(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val finishedAtMs: Long)
data class CorrectSkippedExerciseRequest(
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val actualExerciseId: UUID,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val sets: List<SetExecutionRequest>,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val notes: String? = null,
)
data class WorkoutIdResponse(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: UUID)

internal fun parseWorkoutDate(value: String): LocalDate {
    require(Regex("\\d{4}-\\d{2}-\\d{2}").matches(value)) { "Date must be YYYY-MM-DD" }
    return try {
        LocalDate.parse(value)
    } catch (_: DateTimeParseException) {
        throw IllegalArgumentException("Invalid calendar date")
    }
}

internal fun parseWorkoutInstant(milliseconds: Long): Instant {
    require(milliseconds in 0..253_402_300_799_999L) { "Time must be Unix milliseconds" }
    return Instant.ofEpochMilli(milliseconds)
}

private fun parseKind(value: String): SetKind = SetKind.entries.firstOrNull {
    it.name.lowercase(Locale.ROOT) == value
} ?: throw IllegalArgumentException("Invalid set kind")

private fun parseOutcome(value: String): SetOutcome = SetOutcome.entries.firstOrNull {
    it.name.lowercase(Locale.ROOT) == value
} ?: throw IllegalArgumentException("Invalid set outcome")

data class SupersetRequest(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "IDs of adjacent planned exercises, with equal set counts") val plannedExerciseIds: List<UUID>)


data class AddWorkoutExerciseRequest(val exerciseId: UUID, val notes: String? = null)
data class RecordPlannedExerciseSetRequest(val actualExerciseId: UUID? = null, val set: SetExecutionRequest)

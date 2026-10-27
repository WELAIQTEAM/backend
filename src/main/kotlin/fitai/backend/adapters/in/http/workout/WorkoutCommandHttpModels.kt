package fitai.backend.adapters.`in`.http.workout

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

data class CreateWorkoutRequest(val title: String, val scheduledDate: String? = null, val startNow: Boolean = false)
data class UpdateWorkoutRequest(val title: String, val scheduledDate: String, val notes: String? = null)
data class PlannedSetRequest(
    val setKind: String = "working",
    val minReps: Int? = null,
    val maxReps: Int? = null,
    val targetWeightKg: BigDecimal? = null,
    val targetDurationSec: Int? = null,
    val targetDistanceM: BigDecimal? = null,
) {
    fun toDraft() = PlannedSetDraft(
        parseKind(setKind), minReps, maxReps, targetWeightKg, targetDurationSec, targetDistanceM,
    )
}

data class PlannedExerciseRequest(
    val exerciseId: UUID,
    val notes: String? = null,
    val sets: List<PlannedSetRequest> = emptyList(),
) {
    fun toCommand() = PlannedExerciseCommand(exerciseId, notes, sets.map { it.toDraft() })
}

data class ReplaceWorkoutPlanRequest(val exercises: List<PlannedExerciseRequest>)
data class SelectWorkoutExerciseRequest(
    val actualExerciseId: UUID,
    val plannedExerciseId: UUID? = null,
    val notes: String? = null,
)
data class ChangeSelectedExerciseRequest(val actualExerciseId: UUID, val notes: String? = null)
data class UpdateExecutionNotesRequest(val notes: String? = null)
data class SetExecutionRequest(
    val outcome: String,
    val plannedSetId: UUID? = null,
    val setKind: String = "working",
    val reps: Int? = null,
    val weightKg: BigDecimal? = null,
    val durationSec: Int? = null,
    val distanceM: BigDecimal? = null,
) {
    fun toValues() = SetValues(
        parseOutcome(outcome), plannedSetId, parseKind(setKind), reps, weightKg, durationSec, distanceM,
    )
}

data class FinishWorkoutRequest(
    val confirmSkips: Boolean = false,
    val skipPlannedExerciseIds: List<UUID> = emptyList(),
    val skipPlannedSetIds: List<UUID> = emptyList(),
)
data class CorrectWorkoutFinishTimeRequest(val finishedAtMs: Long)
data class CorrectSkippedExerciseRequest(
    val actualExerciseId: UUID,
    val sets: List<SetExecutionRequest>,
    val notes: String? = null,
)
data class WorkoutIdResponse(val id: UUID)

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

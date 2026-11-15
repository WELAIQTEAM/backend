package fitai.backend.core.application.commands.workout

import fitai.backend.core.domain.model.workout.PlannedSetDraft
import fitai.backend.core.domain.model.workout.SetValues
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class UpdateWorkoutMetadataCommand(
    val userId: String,
    val workoutId: UUID,
    val title: String,
    val scheduledDate: LocalDate,
    val notes: String?,
)

data class PlannedExerciseCommand(
    val exerciseId: UUID,
    val notes: String? = null,
    val sets: List<PlannedSetDraft> = emptyList(),
)

data class ReplaceWorkoutPlanCommand(
    val userId: String,
    val workoutId: UUID,
    val exercises: List<PlannedExerciseCommand>,
)

data class WorkoutByIdCommand(val userId: String, val workoutId: UUID)
data class ReorderWorkoutExercisesCommand(val userId: String, val workoutId: UUID, val plannedExerciseIds: List<UUID>)

data class SelectWorkoutExerciseCommand(
    val userId: String,
    val workoutId: UUID,
    val actualExerciseId: UUID,
    val plannedExerciseId: UUID? = null,
    val notes: String? = null,
)

data class ChangeSelectedExerciseCommand(
    val userId: String,
    val workoutId: UUID,
    val executionId: UUID,
    val actualExerciseId: UUID,
    val notes: String?,
)

data class UpdateExecutionNotesCommand(
    val userId: String,
    val workoutId: UUID,
    val executionId: UUID,
    val notes: String?,
)

data class CancelExerciseSelectionCommand(val userId: String, val workoutId: UUID, val executionId: UUID)
data class SkipPlannedExerciseCommand(val userId: String, val workoutId: UUID, val plannedExerciseId: UUID)

data class RecordWorkoutSetCommand(
    val userId: String,
    val workoutId: UUID,
    val executionId: UUID,
    val values: SetValues,
)

data class UpdateWorkoutSetCommand(val userId: String, val workoutId: UUID, val setId: UUID, val values: SetValues)
data class DeleteWorkoutSetCommand(val userId: String, val workoutId: UUID, val setId: UUID)

data class FinishWorkoutCommand(
    val userId: String,
    val workoutId: UUID,
    val confirmSkips: Boolean = false,
    val expectedExercises: List<UUID> = emptyList(),
    val expectedSets: List<UUID> = emptyList(),
)

data class CorrectWorkoutFinishTimeCommand(val userId: String, val workoutId: UUID, val finishedAt: Instant)

data class CorrectSkippedExerciseCommand(
    val userId: String,
    val workoutId: UUID,
    val executionId: UUID,
    val actualExerciseId: UUID,
    val sets: List<SetValues>,
    val notes: String?,
)

data class CreateWorkoutSupersetCommand(val userId: String, val workoutId: UUID, val plannedExerciseIds: List<UUID>)
data class UpdateWorkoutSupersetCommand(val userId: String, val workoutId: UUID, val supersetId: UUID, val plannedExerciseIds: List<UUID>)
data class RemoveWorkoutSupersetCommand(val userId: String, val workoutId: UUID, val supersetId: UUID)


data class AddWorkoutExerciseCommand(val userId: String, val workoutId: UUID, val exerciseId: UUID, val notes: String? = null)
data class RecordPlannedExerciseSetCommand(val userId: String, val workoutId: UUID, val plannedExerciseId: UUID, val actualExerciseId: UUID?, val values: SetValues)

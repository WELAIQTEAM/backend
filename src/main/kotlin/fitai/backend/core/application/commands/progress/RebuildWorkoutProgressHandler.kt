package fitai.backend.core.application.commands.progress

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.core.domain.model.progress.WorkoutProgressCalculator
import fitai.backend.core.domain.model.workout.ExerciseOutcome
import fitai.backend.core.ports.catalog.CatalogReadRepository
import fitai.backend.core.ports.progress.ProgressProjectionRepository
import fitai.backend.core.ports.workout.WorkoutRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class RebuildWorkoutProgressCommand(val userId: String, val workoutId: UUID)

@Service
class RebuildWorkoutProgressHandler(
    private val workoutRepository: WorkoutRepository,
    private val catalogRepository: CatalogReadRepository,
    private val progressProjectionRepository: ProgressProjectionRepository,
) {
    @Transactional
    fun handle(command: RebuildWorkoutProgressCommand) {
        // The workout lock keeps corrections and projection replacement ordered.
        val workout = workoutRepository.findForUpdate(command.userId, command.workoutId) ?: return
        if (workout.finishedAt == null) return
        val exerciseIds = workout.exerciseExecutions.filter { it.outcome == ExerciseOutcome.PERFORMED }
            .mapNotNull { it.actualExerciseId }.distinct()
        val measurementTypes = catalogRepository.exercisesByIds(exerciseIds).associate { exercise ->
            exercise.id to requireNotNull(MeasurementType.entries.find { it.wireValue == exercise.measurementType }) {
                "Unknown measurement type for exercise ${exercise.id}"
            }
        }
        val progress = WorkoutProgressCalculator.calculate(workout, measurementTypes)
        progressProjectionRepository.replace(progress)
    }
}

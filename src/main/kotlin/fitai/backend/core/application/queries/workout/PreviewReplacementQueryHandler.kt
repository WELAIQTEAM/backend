package fitai.backend.core.application.queries.workout

import fitai.backend.core.domain.model.template.StartExerciseReplacement
import fitai.backend.core.domain.model.template.TemplateExercise
import fitai.backend.core.domain.model.workout.ReplacementTargets
import fitai.backend.core.ports.template.TemplateRepository
import fitai.backend.core.ports.workout.WorkoutExerciseCatalog
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.map
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

data class PreviewReplacementQuery(
    val userId: String,
    val templateId: UUID,
    val templateExerciseId: UUID,
    val exerciseId: UUID,
)

@Service
class PreviewReplacementQueryHandler(
    private val templateRepository: TemplateRepository,
    private val workoutRepository: WorkoutRepository,
    private val exerciseCatalog: WorkoutExerciseCatalog,
) {
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun handle(query: PreviewReplacementQuery): DomainResult<TemplateExercise> {
        val template = templateRepository.find(query.userId, query.templateId)
            ?: return DomainResult.failure("template.not_found", "Workout template was not found")
        val replacement = StartExerciseReplacement(query.templateExerciseId, query.exerciseId)
        return templateRepository.resolve(template).replaceRows(listOf(replacement)) { id ->
            exerciseCatalog.measurementType(id)?.let { type ->
                ReplacementTargets(type, workoutRepository.lastPerformedSets(query.userId, id))
            }
        }.map { preview -> preview.exercises.single { it.templateExerciseId == query.templateExerciseId } }
    }
}

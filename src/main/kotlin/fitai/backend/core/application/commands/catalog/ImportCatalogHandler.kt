package fitai.backend.core.application.commands.catalog

import fitai.backend.core.domain.model.catalog.CatalogImportBatch
import fitai.backend.core.domain.model.catalog.CategoryInput
import fitai.backend.core.domain.model.catalog.Exercise
import fitai.backend.core.domain.model.catalog.ExerciseDefinition
import fitai.backend.core.domain.model.catalog.MuscleInput
import fitai.backend.core.domain.model.catalog.MuscleProfileInput
import fitai.backend.core.ports.catalog.CatalogRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ImportCatalogHandler(private val repository: CatalogRepository) {
    @Transactional
    fun handle(command: CatalogImportCommand): CatalogImportResult {
        val exercises = command.exercises.map { item ->
            val definition = ExerciseDefinition(
                item.sourceId, item.categoryId, item.name, item.measurementType,
                item.description, item.warning, item.instructionText, item.imgUrl, item.videoUrl,
                item.muscles.map { MuscleProfileInput(it.muscleId, it.profileKind, it.displayPercentage) },
                item.alternativeIds, item.alternativeSourceIds,
            )
            val existing = repository.findForImport(item.id, item.sourceId)
            val result = if (existing == null) Exercise.create(item.id, definition) else existing.update(definition)
            when (result) {
                is DomainResult.Success -> result.value
                is DomainResult.Failure -> throw CatalogRuleViolation(result.error.message)
            }
        }
        val batch = when (val result = CatalogImportBatch.create(
            command.categories.map { CategoryInput(it.id, it.name, it.parentCategoryId) },
            command.muscles.map { MuscleInput(it.id, it.name, it.parentMuscleId) },
            exercises,
        )) {
            is DomainResult.Success -> result.value
            is DomainResult.Failure -> throw CatalogRuleViolation(result.error.message)
        }
        return repository.importCatalog(batch)
    }
}

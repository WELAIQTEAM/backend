package fitai.backend.core.application.commands.catalog

import fitai.backend.core.domain.model.catalog.CatalogImportBatch
import fitai.backend.core.domain.model.exercise.CategoryInput
import fitai.backend.core.domain.model.exercise.Exercise
import fitai.backend.core.domain.model.exercise.input.ExerciseInput
import fitai.backend.core.domain.model.exercise.MuscleInput
import fitai.backend.core.domain.model.exercise.input.MuscleProfileInput
import fitai.backend.core.ports.catalog.CatalogRepository
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.interceptor.TransactionAspectSupport
import org.springframework.transaction.support.TransactionSynchronizationManager

@Service
class ImportCatalogCommandHandler(
    private val catalogRepository: CatalogRepository
) {
    @Transactional
    fun handle(command: CatalogImportCommand): DomainResult<CatalogImportResult> {
        val exercises = command.exercises.map { item ->
            val input = ExerciseInput(
                item.sourceId, item.categoryId, item.name, item.measurementType,
                item.description, item.warning, item.instructionText, item.imgUrl, item.videoUrl,
                item.muscles.map { MuscleProfileInput(it.muscleId, it.profileKind, it.displayPercentage) },
                item.alternativeIds, item.alternativeSourceIds, item.equipment,
            )
            val existing = when (val result = catalogRepository.findForImport(item.id, item.sourceId)) {
                is DomainResult.Success -> result.value
                is DomainResult.Failure -> return result
            }
            val result =
                Exercise.create(existing?.id ?: item.id, input.copy(sourceId = input.sourceId ?: existing?.sourceId))

            when (result) {
                is DomainResult.Success -> result.value
                is DomainResult.Failure -> return DomainResult.failure(result.error)
            }
        }
        val batch = when (val result = CatalogImportBatch.create(
            command.categories.map { CategoryInput(it.id, it.name, it.parentCategoryId) },
            command.muscles.map { MuscleInput(it.id, it.name, it.parentMuscleId) },
            exercises,
        )) {
            is DomainResult.Success -> result.value
            is DomainResult.Failure -> return DomainResult.failure(result.error)
        }
        val result = catalogRepository.importCatalog(batch)
        if (result is DomainResult.Failure && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly()
        }
        return result
    }
}

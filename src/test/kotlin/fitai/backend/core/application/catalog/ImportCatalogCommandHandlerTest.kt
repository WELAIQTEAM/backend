package fitai.backend.core.application.catalog

import fitai.backend.core.application.commands.catalog.CatalogImportCommand
import fitai.backend.core.application.commands.catalog.CatalogImportResult
import fitai.backend.core.application.commands.catalog.CategoryImport
import fitai.backend.core.application.commands.catalog.ExerciseImport
import fitai.backend.core.application.commands.catalog.ImportCatalogCommandHandler
import fitai.backend.core.domain.model.catalog.CatalogImportBatch
import fitai.backend.core.ports.catalog.CatalogRepository
import fitai.backend.core.ports.catalog.ExerciseImportIdentity
import org.junit.jupiter.api.Assertions.assertEquals
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import org.junit.jupiter.api.Test
import java.util.UUID

class ImportCatalogCommandHandlerTest {
    private class RecordingRepository : CatalogRepository {
        var failure: DomainResult.Failure? = null
        var calls = 0
        var imported: CatalogImportBatch? = null
        override fun findForImport(requestedId: UUID?, sourceId: Int?) =
            DomainResult.success(imported?.exercises?.firstOrNull { it.id == requestedId || (sourceId != null && it.sourceId == sourceId) }
                ?.let { ExerciseImportIdentity(it.id, it.sourceId) })
        override fun importCatalog(command: CatalogImportBatch): DomainResult<CatalogImportResult> {
            calls++
            failure?.let { return it }
            imported = command
            return DomainResult.success(CatalogImportResult(command.exercises.size, 0))
        }
    }

    private fun exercise(sourceId: Int = 1) = ExerciseImport(
        sourceId = sourceId, categoryId = 10, name = "Row", measurementType = "reps_weight",
    )

    @Test
    fun `valid import reaches repository`() {
        val repository = RecordingRepository()
        val result = ImportCatalogCommandHandler(repository).handle(
            CatalogImportCommand(categories = listOf(CategoryImport(10, "Strength")), exercises = listOf(exercise())),
        )
        assertEquals(DomainResult.success(CatalogImportResult(1, 0)), result)
        assertEquals(1, repository.calls)
        assertEquals(4, repository.imported?.exercises?.single()?.id?.version())
    }

    @Test
    fun `repository rule violations and conflicts become failures`() {
        val repository = RecordingRepository()
        val handler = ImportCatalogCommandHandler(repository)
        val command = CatalogImportCommand(exercises = listOf(exercise()))

        repository.failure = DomainResult.Failure(DomainError("catalog.import.invalid", "Unknown exercise category"))
        val invalid = handler.handle(command) as DomainResult.Failure
        assertEquals("catalog.import.invalid", invalid.error.code)
        assertEquals("Unknown exercise category", invalid.error.message)

        repository.failure = DomainResult.Failure(DomainError("catalog.import.conflict", "Exercise identity conflict"))
        val conflict = handler.handle(command) as DomainResult.Failure
        assertEquals("catalog.import.conflict", conflict.error.code)
        assertEquals("Exercise identity conflict", conflict.error.message)
    }

    @Test
    fun `repeat import updates the existing aggregate without changing its ID`() {
        val repository = RecordingRepository()
        val handler = ImportCatalogCommandHandler(repository)
        handler.handle(CatalogImportCommand(exercises = listOf(exercise())))
        val originalId = repository.imported!!.exercises.single().id

        handler.handle(CatalogImportCommand(exercises = listOf(exercise().copy(name = "Seated row"))))

        assertEquals(originalId, repository.imported!!.exercises.single().id)
        assertEquals("Seated row", repository.imported!!.exercises.single().name.value)
    }

    @Test
    fun `import by ID retains existing source ID when omitted`() {
        val repository = RecordingRepository()
        val handler = ImportCatalogCommandHandler(repository)
        handler.handle(CatalogImportCommand(exercises = listOf(exercise())))
        val originalId = repository.imported!!.exercises.single().id

        handler.handle(CatalogImportCommand(exercises = listOf(exercise().copy(id = originalId, sourceId = null))))

        assertEquals(originalId, repository.imported!!.exercises.single().id)
        assertEquals(1, repository.imported!!.exercises.single().sourceId)
    }

    @Test
    fun `category cycle and duplicate exercise identity are rejected before writing`() {
        val repository = RecordingRepository()
        val handler = ImportCatalogCommandHandler(repository)
        val cycle = handler.handle(CatalogImportCommand(
            categories = listOf(CategoryImport(10, "A", 11), CategoryImport(11, "B", 10)),
            exercises = listOf(exercise()),
        ))
        val duplicate = handler.handle(CatalogImportCommand(exercises = listOf(exercise(), exercise())))
        assertEquals(true, cycle is DomainResult.Failure)
        assertEquals(true, duplicate is DomainResult.Failure)
        assertEquals(0, repository.calls)
    }

    @Test
    fun `exercise requires stable identity and known measurement type`() {
        val repository = RecordingRepository()
        val handler = ImportCatalogCommandHandler(repository)
        val missingId = handler.handle(CatalogImportCommand(exercises = listOf(exercise().copy(sourceId = null))))
        val invalidMeasurement = handler.handle(CatalogImportCommand(exercises = listOf(exercise().copy(measurementType = "weight"))))
        assertEquals(true, missingId is DomainResult.Failure)
        assertEquals(true, invalidMeasurement is DomainResult.Failure)
        assertEquals(0, repository.calls)
    }
}

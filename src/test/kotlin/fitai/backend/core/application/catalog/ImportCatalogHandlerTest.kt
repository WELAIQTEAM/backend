package fitai.backend.core.application.catalog

import fitai.backend.core.application.commands.catalog.CatalogImportCommand
import fitai.backend.core.application.commands.catalog.CatalogImportResult
import fitai.backend.core.application.commands.catalog.CatalogRuleViolation
import fitai.backend.core.application.commands.catalog.CategoryImport
import fitai.backend.core.application.commands.catalog.ExerciseImport
import fitai.backend.core.application.commands.catalog.ImportCatalogHandler
import fitai.backend.core.domain.model.catalog.CatalogImportBatch
import fitai.backend.core.ports.catalog.CatalogRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.util.UUID

class ImportCatalogHandlerTest {
    private class RecordingRepository : CatalogRepository {
        var calls = 0
        var imported: CatalogImportBatch? = null
        override fun findForImport(requestedId: UUID?, sourceId: Int?) =
            imported?.exercises?.firstOrNull { it.id == requestedId || (sourceId != null && it.sourceId == sourceId) }
        override fun importCatalog(command: CatalogImportBatch): CatalogImportResult {
            calls++
            imported = command
            return CatalogImportResult(command.exercises.size, 0)
        }
    }

    private fun exercise(sourceId: Int = 1) = ExerciseImport(
        sourceId = sourceId, categoryId = 10, name = "Row", measurementType = "reps_weight",
    )

    @Test
    fun `valid import reaches repository`() {
        val repository = RecordingRepository()
        val result = ImportCatalogHandler(repository).handle(
            CatalogImportCommand(categories = listOf(CategoryImport(10, "Strength")), exercises = listOf(exercise())),
        )
        assertEquals(CatalogImportResult(1, 0), result)
        assertEquals(1, repository.calls)
        assertEquals(4, repository.imported?.exercises?.single()?.id?.version())
    }

    @Test
    fun `repeat import updates the existing aggregate without changing its ID`() {
        val repository = RecordingRepository()
        val handler = ImportCatalogHandler(repository)
        handler.handle(CatalogImportCommand(exercises = listOf(exercise())))
        val originalId = repository.imported!!.exercises.single().id

        handler.handle(CatalogImportCommand(exercises = listOf(exercise().copy(name = "Seated row"))))

        assertEquals(originalId, repository.imported!!.exercises.single().id)
        assertEquals("Seated row", repository.imported!!.exercises.single().name.value)
    }

    @Test
    fun `category cycle and duplicate exercise identity are rejected before writing`() {
        val repository = RecordingRepository()
        val handler = ImportCatalogHandler(repository)
        assertThrows(CatalogRuleViolation::class.java) {
            handler.handle(CatalogImportCommand(
                categories = listOf(CategoryImport(10, "A", 11), CategoryImport(11, "B", 10)),
                exercises = listOf(exercise()),
            ))
        }
        assertThrows(CatalogRuleViolation::class.java) {
            handler.handle(CatalogImportCommand(exercises = listOf(exercise(), exercise())))
        }
        assertEquals(0, repository.calls)
    }

    @Test
    fun `exercise requires stable identity and known measurement type`() {
        val repository = RecordingRepository()
        val handler = ImportCatalogHandler(repository)
        assertThrows(CatalogRuleViolation::class.java) {
            handler.handle(CatalogImportCommand(exercises = listOf(exercise().copy(sourceId = null))))
        }
        assertThrows(CatalogRuleViolation::class.java) {
            handler.handle(CatalogImportCommand(exercises = listOf(exercise().copy(measurementType = "weight"))))
        }
        assertEquals(0, repository.calls)
    }
}

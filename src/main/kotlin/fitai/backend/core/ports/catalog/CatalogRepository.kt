package fitai.backend.core.ports.catalog

import fitai.backend.core.application.commands.catalog.CatalogImportResult
import fitai.backend.core.domain.model.catalog.CatalogImportBatch
import fitai.backend.shared.domain.DomainResult
import java.util.UUID

data class ExerciseImportIdentity(val id: UUID, val sourceId: Int?)

interface CatalogRepository {
    fun findForImport(requestedId: UUID?, sourceId: Int?): DomainResult<ExerciseImportIdentity?>

    fun importCatalog(command: CatalogImportBatch): DomainResult<CatalogImportResult>
}

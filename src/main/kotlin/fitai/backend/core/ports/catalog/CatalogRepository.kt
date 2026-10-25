package fitai.backend.core.ports.catalog

import fitai.backend.core.application.commands.catalog.CatalogImportResult
import fitai.backend.core.domain.model.catalog.CatalogImportBatch
import fitai.backend.core.domain.model.catalog.Exercise
import java.util.UUID

interface CatalogRepository {
    fun findForImport(requestedId: UUID?, sourceId: Int?): Exercise?

    fun importCatalog(command: CatalogImportBatch): CatalogImportResult
}

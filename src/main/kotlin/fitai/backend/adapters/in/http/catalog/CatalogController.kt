package fitai.backend.adapters.`in`.http.catalog

import fitai.backend.core.application.commands.catalog.CatalogConflict
import fitai.backend.core.application.commands.catalog.CatalogImportCommand
import fitai.backend.core.application.commands.catalog.CatalogImportResult
import fitai.backend.core.application.commands.catalog.CatalogRuleViolation
import fitai.backend.core.application.commands.catalog.CategoryImport
import fitai.backend.core.application.commands.catalog.ExerciseImport
import fitai.backend.core.application.commands.catalog.ExerciseMuscleImport
import fitai.backend.core.application.commands.catalog.ImportCatalogHandler
import fitai.backend.core.application.commands.catalog.MuscleImport
import io.swagger.v3.oas.annotations.Operation
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.math.BigDecimal
import java.util.UUID

data class CategoryImportRequest(val id: Int, val name: String, val parentCategoryId: Int? = null)
data class MuscleImportRequest(val id: Int, val name: String, val parentMuscleId: Int? = null)
data class ExerciseMuscleImportRequest(val muscleId: Int, val profileKind: String, val displayPercentage: BigDecimal)
data class ExerciseImportRequest(
    val id: UUID? = null,
    val sourceId: Int? = null,
    val categoryId: Int,
    val name: String,
    val measurementType: String,
    val description: String? = null,
    val warning: String? = null,
    val instructionText: String? = null,
    val imgUrl: String? = null,
    val videoUrl: String? = null,
    val muscles: List<ExerciseMuscleImportRequest> = emptyList(),
    val alternativeIds: List<UUID> = emptyList(),
    val alternativeSourceIds: List<Int> = emptyList(),
)

data class CatalogImportRequest(
    val categories: List<CategoryImportRequest> = emptyList(),
    val muscles: List<MuscleImportRequest> = emptyList(),
    val exercises: List<ExerciseImportRequest>,
)

data class CatalogErrorResponse(val detail: String)

@RestController
@RequestMapping("/api/v1/admin/catalog")
class CatalogController(private val importCatalog: ImportCatalogHandler) {
    @Operation(summary = "Import exercise catalog (temporarily public)")
    @PostMapping("/import")
    fun import(@RequestBody request: CatalogImportRequest): CatalogImportResult {
        return importCatalog.handle(
            CatalogImportCommand(
                request.categories.map { CategoryImport(it.id, it.name, it.parentCategoryId) },
                request.muscles.map { MuscleImport(it.id, it.name, it.parentMuscleId) },
                request.exercises.map { item ->
                    ExerciseImport(
                        item.id, item.sourceId, item.categoryId, item.name, item.measurementType,
                        item.description, item.warning, item.instructionText, item.imgUrl, item.videoUrl,
                        item.muscles.map { ExerciseMuscleImport(it.muscleId, it.profileKind, it.displayPercentage) },
                        item.alternativeIds, item.alternativeSourceIds
                    )
                },
            ),
        )
    }
}

@RestControllerAdvice(assignableTypes = [CatalogController::class])
class CatalogAdvice {
    @ExceptionHandler(CatalogRuleViolation::class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    fun invalid(error: CatalogRuleViolation) = CatalogErrorResponse(error.message ?: "Invalid catalog import")

    @ExceptionHandler(HttpMessageNotReadableException::class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    fun unreadable() = CatalogErrorResponse("Invalid catalog import")

    @ExceptionHandler(CatalogConflict::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun conflict(error: CatalogConflict) = CatalogErrorResponse(error.message ?: "Catalog conflict")

    @ExceptionHandler(DataIntegrityViolationException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun integrity() = CatalogErrorResponse("Constraint conflict")
}

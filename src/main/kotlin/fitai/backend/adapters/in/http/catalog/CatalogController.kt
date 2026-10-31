package fitai.backend.adapters.`in`.http.catalog

import io.swagger.v3.oas.annotations.media.Schema

import fitai.backend.core.application.commands.catalog.CatalogConflict
import fitai.backend.core.application.commands.catalog.CatalogImportCommand
import fitai.backend.core.application.commands.catalog.CatalogImportResult
import fitai.backend.core.application.commands.catalog.CatalogRuleViolation
import fitai.backend.core.application.commands.catalog.CategoryImport
import fitai.backend.core.application.commands.catalog.ExerciseImport
import fitai.backend.core.application.commands.catalog.ExerciseMuscleImport
import fitai.backend.core.application.commands.catalog.ImportCatalogCommandHandler
import fitai.backend.core.application.commands.catalog.MuscleImport
import fitai.backend.core.application.queries.catalog.CatalogQueries
import fitai.backend.core.application.queries.catalog.ExerciseSearch
import fitai.backend.core.application.queries.catalog.ExerciseSummaryView
import fitai.backend.shared.domain.fold
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import java.math.BigDecimal
import java.util.UUID

data class CategoryImportRequest(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: Int, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val name: String, @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val parentCategoryId: Int? = null)
data class MuscleImportRequest(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val id: Int, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val name: String, @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val parentMuscleId: Int? = null)
data class ExerciseMuscleImportRequest(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val muscleId: Int, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val profileKind: String, @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val displayPercentage: BigDecimal)
data class ExerciseImportRequest(
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val id: UUID? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val sourceId: Int? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val categoryId: Int,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val name: String,
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val measurementType: String,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val description: String? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val warning: String? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val instructionText: String? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val imgUrl: String? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) val videoUrl: String? = null,
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val muscles: List<ExerciseMuscleImportRequest> = emptyList(),
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val alternativeIds: List<UUID> = emptyList(),
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val alternativeSourceIds: List<Int> = emptyList(),
)

data class CatalogImportRequest(
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val categories: List<CategoryImportRequest> = emptyList(),
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val muscles: List<MuscleImportRequest> = emptyList(),
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val exercises: List<ExerciseImportRequest>,
)

data class CatalogErrorResponse(@field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val detail: String)

@RestController
class CatalogController(
    private val importCatalog: ImportCatalogCommandHandler,
    private val queries: CatalogQueries,
) : CatalogApi {
    override fun import(request: CatalogImportRequest): CatalogImportResult {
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
        ).fold(
            onSuccess = { it },
            onFailure = {
                if (it.code == "catalog.import.conflict") throw CatalogConflict(it.message)
                throw CatalogRuleViolation(it.message)
            },
        )
    }

    override fun categories(jwt: Jwt) = queries.categories()

    override fun muscles(jwt: Jwt) = queries.muscles()

    override fun exercises(
        jwt: Jwt, q: String?, categoryId: Int?, muscleId: Int?, measurementType: String?, limit: Int, offset: Int,
    ): List<ExerciseSummaryView> {
        require(limit in 1..100 && offset >= 0 &&
            (measurementType == null || measurementType in MEASUREMENT_TYPES)) { "Invalid exercise search" }
        return queries.exercises(ExerciseSearch(q, categoryId, muscleId, measurementType, limit, offset))
    }

    override fun exercise(jwt: Jwt, exerciseId: UUID): ResponseEntity<Any> =
        queries.exercise(exerciseId)?.let { ResponseEntity.ok(it) }
            ?: ResponseEntity.status(HttpStatus.NOT_FOUND).body(CatalogErrorResponse("Resource not found"))

    override fun alternatives(jwt: Jwt, exerciseId: UUID): ResponseEntity<Any> =
        queries.alternatives(exerciseId)?.let { ResponseEntity.ok(it) }
            ?: ResponseEntity.status(HttpStatus.NOT_FOUND).body(CatalogErrorResponse("Resource not found"))

    companion object {
        private val MEASUREMENT_TYPES = setOf("reps", "reps_weight", "duration", "distance_duration")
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

    @ExceptionHandler(IllegalArgumentException::class, MethodArgumentTypeMismatchException::class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    fun invalidQuery() = CatalogErrorResponse("Invalid catalog query")
}

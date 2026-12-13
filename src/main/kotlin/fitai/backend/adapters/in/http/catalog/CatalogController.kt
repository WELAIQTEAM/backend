package fitai.backend.adapters.`in`.http.catalog

import io.swagger.v3.oas.annotations.media.Schema
import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.shared.domain.DomainError

import fitai.backend.core.application.commands.catalog.CatalogImportCommand
import fitai.backend.core.application.commands.catalog.CatalogImportResult
import fitai.backend.core.application.commands.catalog.CategoryImport
import fitai.backend.core.application.commands.catalog.ExerciseImport
import fitai.backend.core.application.commands.catalog.ExerciseMuscleImport
import fitai.backend.core.application.commands.catalog.ImportCatalogCommandHandler
import fitai.backend.core.application.commands.catalog.MuscleImport
import fitai.backend.core.application.queries.catalog.CategoryView
import fitai.backend.core.application.queries.catalog.GetExerciseAlternativesQuery
import fitai.backend.core.application.queries.catalog.GetExerciseAlternativesQueryHandler
import fitai.backend.core.application.queries.catalog.GetExerciseQuery
import fitai.backend.core.application.queries.catalog.GetExerciseQueryHandler
import fitai.backend.core.application.queries.catalog.ListCategoriesQuery
import fitai.backend.core.application.queries.catalog.ListCategoriesQueryHandler
import fitai.backend.core.application.queries.catalog.ListMusclesQuery
import fitai.backend.core.application.queries.catalog.ListMusclesQueryHandler
import fitai.backend.core.application.queries.catalog.MuscleView
import fitai.backend.core.application.queries.catalog.SearchExercisesQuery
import fitai.backend.core.application.queries.catalog.SearchExercisesQueryHandler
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
    val equipment: String? = null,
)

data class CatalogImportRequest(
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val categories: List<CategoryImportRequest> = emptyList(),
    @field:Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED) val muscles: List<MuscleImportRequest> = emptyList(),
    @field:Schema(requiredMode = Schema.RequiredMode.REQUIRED) val exercises: List<ExerciseImportRequest>,
)


@RestController
class CatalogController(
    private val importCatalog: ImportCatalogCommandHandler,
    private val listCategoriesHandler: ListCategoriesQueryHandler,
    private val listMusclesHandler: ListMusclesQueryHandler,
    private val searchExercisesHandler: SearchExercisesQueryHandler,
    private val getExerciseHandler: GetExerciseQueryHandler,
    private val getExerciseAlternativesHandler: GetExerciseAlternativesQueryHandler,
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
                        item.alternativeIds, item.alternativeSourceIds, item.equipment
                    )
                },
            ),
        ).fold(
            onSuccess = { it },
            onFailure = {
                throw CatalogHttpException(it)
            },
        )
    }

    override fun categories(jwt: Jwt): List<CategoryView> {
        val query = ListCategoriesQuery
        return listCategoriesHandler.handle(query)
    }

    override fun muscles(jwt: Jwt): List<MuscleView> {
        val query = ListMusclesQuery
        return listMusclesHandler.handle(query)
    }

    override fun exercises(
        jwt: Jwt, q: String?, categoryId: Int?, muscleId: Int?, measurementType: String?, limit: Int, offset: Int,
    ): List<ExerciseSummaryView> {
        require(limit in 1..100 && offset >= 0 &&
            (measurementType == null || measurementType in MEASUREMENT_TYPES)) { "Invalid exercise search" }
        val query = SearchExercisesQuery(
            query = q,
            categoryId = categoryId,
            muscleId = muscleId,
            measurementType = measurementType,
            limit = limit,
            offset = offset,
        )
        return searchExercisesHandler.handle(query)
    }

    override fun exercise(jwt: Jwt, exerciseId: UUID): ResponseEntity<Any> {
        val query = GetExerciseQuery(exerciseId = exerciseId)
        return getExerciseHandler.handle(query).fold(
            onSuccess = { ResponseEntity.ok(it) },
            onFailure = { ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponse(it)) },
        )
    }

    override fun alternatives(jwt: Jwt, exerciseId: UUID): ResponseEntity<Any> {
        val query = GetExerciseAlternativesQuery(exerciseId = exerciseId)
        return getExerciseAlternativesHandler.handle(query).fold(
            onSuccess = { ResponseEntity.ok(it) },
            onFailure = { ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponse(it)) },
        )
    }

    companion object {
        private val MEASUREMENT_TYPES = setOf("reps", "reps_weight", "duration", "distance_duration")
    }
}

@RestControllerAdvice(assignableTypes = [CatalogController::class])
class CatalogAdvice {
    @ExceptionHandler(CatalogHttpException::class)
    fun invalid(error: CatalogHttpException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(if (error.error.code == "catalog.import.conflict") HttpStatus.CONFLICT else HttpStatus.UNPROCESSABLE_CONTENT)
            .body(ErrorResponse(error.error))

    @ExceptionHandler(HttpMessageNotReadableException::class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    fun unreadable() = ErrorResponse("catalog.request.invalid", "Invalid catalog import")

    @ExceptionHandler(DataIntegrityViolationException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun integrity() = ErrorResponse("catalog.constraint.conflict", "Constraint conflict")

    @ExceptionHandler(IllegalArgumentException::class, MethodArgumentTypeMismatchException::class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    fun invalidQuery() = ErrorResponse("catalog.request.invalid", "Invalid catalog query")
}

class CatalogHttpException(val error: DomainError) : RuntimeException(error.message)

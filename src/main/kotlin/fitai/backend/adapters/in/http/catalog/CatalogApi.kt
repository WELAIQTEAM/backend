package fitai.backend.adapters.`in`.http.catalog

import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.core.application.commands.catalog.CatalogImportResult
import fitai.backend.core.application.queries.catalog.CategoryView
import fitai.backend.core.application.queries.catalog.ExerciseAlternativeView
import fitai.backend.core.application.queries.catalog.ExerciseDetailView
import fitai.backend.core.application.queries.catalog.ExerciseSummaryView
import fitai.backend.core.application.queries.catalog.MuscleView
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import java.util.UUID

/** HTTP contract shared by catalog import and catalog queries. */
@Tag(name = "Catalog")
@RequestMapping("/api/v1")
interface CatalogApi {
    @Operation(summary = "Import exercise catalog (temporarily public)")
    @PostMapping("/admin/catalog/import")
    fun import(@RequestBody request: CatalogImportRequest): CatalogImportResult

    @Operation(summary = "List exercise categories")
    @GetMapping("/exercise-categories")
    fun categories(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt): List<CategoryView>

    @Operation(summary = "List muscles")
    @GetMapping("/muscles")
    fun muscles(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt): List<MuscleView>

    @Operation(summary = "Search exercises")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Exercises", content = [Content(array = ArraySchema(schema = Schema(implementation = ExerciseSummaryView::class)))]),
        ApiResponse(responseCode = "422", description = "Invalid query", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @GetMapping("/exercises")
    fun exercises(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @RequestParam(name = "q", required = false) q: String?,
        @RequestParam(name = "category_id", required = false) categoryId: Int?,
        @RequestParam(name = "muscle_id", required = false) muscleId: Int?,
        @RequestParam(name = "measurement_type", required = false) measurementType: String?,
        @RequestParam(name = "limit", defaultValue = "50") limit: Int,
        @RequestParam(name = "offset", defaultValue = "0") offset: Int,
    ): List<ExerciseSummaryView>

    @Operation(summary = "Get exercise")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Exercise", content = [Content(schema = Schema(implementation = ExerciseDetailView::class))]),
        ApiResponse(responseCode = "404", description = "Exercise not found", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @GetMapping("/exercises/{exercise_id}")
    fun exercise(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable("exercise_id") exerciseId: UUID,
    ): ResponseEntity<Any>

    @Operation(summary = "List exercise alternatives", description = "Ordered catalog cards with category, optional img_url, primary_muscle and equipment. Search locally.")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Alternatives", content = [Content(array = ArraySchema(schema = Schema(implementation = ExerciseAlternativeView::class)))]),
        ApiResponse(responseCode = "404", description = "Exercise not found", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    @GetMapping("/exercises/{exercise_id}/alternatives")
    fun alternatives(
        @Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt,
        @PathVariable("exercise_id") exerciseId: UUID,
    ): ResponseEntity<Any>
}

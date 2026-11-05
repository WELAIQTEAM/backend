package fitai.backend.adapters.`in`.mcp.catalog

import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.queries.catalog.CatalogQueries
import fitai.backend.core.application.queries.catalog.ExerciseAlternativeView
import fitai.backend.core.application.queries.catalog.ExerciseDetailView
import fitai.backend.core.application.queries.catalog.ExerciseSearch
import fitai.backend.core.application.queries.catalog.ExerciseSummaryView
import fitai.backend.core.application.queries.catalog.MuscleView
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class CatalogMcpTools(
    private val queries: CatalogQueries,
) : CatalogMcpApi {
    @McpTool(name = "search_muscles", description = "Find catalog muscles by name and return their IDs for exercise muscle profiles.")
    override fun searchMuscles(
        @McpToolParam(required = false) query: String?,
        @McpToolParam(description = "Maximum 100 results") limit: Int,
    ): List<MuscleView> {
        currentMcpUserId()
        return queries.searchMuscles(query, limit.coerceIn(1, 100))
    }

    @McpTool(name = "search_exercises", description = "Find catalog exercises by name, category, or muscle.")
    override fun searchExercises(
        @McpToolParam(required = false) query: String?,
        @McpToolParam(required = false) categoryId: Int?,
        @McpToolParam(required = false) muscleId: Int?,
        @McpToolParam(description = "Maximum 100 results") limit: Int,
    ): List<ExerciseSummaryView> {
        currentMcpUserId()
        return queries.exercises(ExerciseSearch(query, categoryId, muscleId, null, limit.coerceIn(1, 100), 0))
    }

    @McpTool(name = "get_exercise", description = "Get an exercise's instructions, measurement type, media, and muscle profile.")
    override fun getExercise(@McpToolParam exerciseId: String): ExerciseDetailView {
        currentMcpUserId()
        return queries.exercise(parseMcpUuid(exerciseId, "exercise_id"))
            ?: error("Exercise not found")
    }

    @McpTool(name = "get_exercise_alternatives", description = "Get suggested replacements for an exercise.")
    override fun getExerciseAlternatives(@McpToolParam exerciseId: String): List<ExerciseAlternativeView> {
        currentMcpUserId()
        return queries.alternatives(parseMcpUuid(exerciseId, "exercise_id"))
            ?: error("Exercise not found")
    }
}

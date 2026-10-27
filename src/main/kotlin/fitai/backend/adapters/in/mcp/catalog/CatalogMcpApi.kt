package fitai.backend.adapters.`in`.mcp.catalog

import fitai.backend.core.application.queries.catalog.ExerciseAlternativeView
import fitai.backend.core.application.queries.catalog.ExerciseDetailView
import fitai.backend.core.application.queries.catalog.ExerciseSummaryView
import org.springframework.ai.mcp.annotation.McpTool

interface CatalogMcpApi {
    @McpTool(name = "search_exercises", description = "Find catalog exercises by name, category, or muscle.")
    fun searchExercises(query: String?, categoryId: Int?, muscleId: Int?, limit: Int): List<ExerciseSummaryView>
    @McpTool(name = "get_exercise", description = "Get an exercise's instructions, measurement type, media, and muscle profile.")
    fun getExercise(exerciseId: String): ExerciseDetailView
    @McpTool(name = "get_exercise_alternatives", description = "Get suggested replacements for an exercise.")
    fun getExerciseAlternatives(exerciseId: String): List<ExerciseAlternativeView>
}

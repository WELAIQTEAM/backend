package fitai.backend.adapters.`in`.mcp.catalog

import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.queries.catalog.GetExerciseAlternativesQuery
import fitai.backend.core.application.queries.catalog.GetExerciseAlternativesQueryHandler
import fitai.backend.core.application.queries.catalog.ExerciseAlternativeView
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class GetExerciseAlternativesMcpTool(
    private val getExerciseAlternativesHandler: GetExerciseAlternativesQueryHandler,
) {
    @McpTool(name = "get_exercise_alternatives", description = "Get suggested replacements for an exercise.")
    fun getExerciseAlternatives(@McpToolParam exerciseId: String): List<ExerciseAlternativeView> {
        currentMcpUserId()
        val query = GetExerciseAlternativesQuery(exerciseId = parseMcpUuid(exerciseId, "exercise_id"))
        return getExerciseAlternativesHandler.handle(query).fold(
            onSuccess = { it },
            onFailure = { error("Exercise not found") },
        )
    }
}

package fitai.backend.adapters.`in`.mcp.catalog

import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.queries.catalog.GetExerciseQuery
import fitai.backend.core.application.queries.catalog.GetExerciseQueryHandler
import fitai.backend.core.application.queries.catalog.ExerciseDetailView
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class GetExerciseMcpTool(
    private val getExerciseHandler: GetExerciseQueryHandler,
) {
    @McpTool(name = "get_exercise", description = "Get an exercise's instructions, measurement type, media, and muscle profile.")
    fun getExercise(@McpToolParam exerciseId: String): ExerciseDetailView {
        currentMcpUserId()
        val query = GetExerciseQuery(exerciseId = parseMcpUuid(exerciseId, "exercise_id"))
        return getExerciseHandler.handle(query).fold(
            onSuccess = { it },
            onFailure = { error("Exercise not found") },
        )
    }
}

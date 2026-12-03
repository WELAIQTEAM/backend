package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.CompletionPreviewResponse
import fitai.backend.adapters.`in`.http.workout.toHttp
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.queries.workout.GetCompletionPreviewQuery
import fitai.backend.core.application.queries.workout.GetCompletionPreviewQueryHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class PreviewWorkoutCompletionMcpTool(
    private val getCompletionPreview: GetCompletionPreviewQueryHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "preview_workout_completion",
        description = "Show planned exercises and sets still awaiting a result."
    )
    fun previewWorkoutCompletion(@McpToolParam(description = "UUID of the workout") workoutId: String): CompletionPreviewResponse {
        val query = GetCompletionPreviewQuery(
            userId = workout.userId(),
            workoutId = parseMcpUuid(workoutId, "workout_id"),
        )
        return getCompletionPreview.handle(query).fold(
            onSuccess = { it.toHttp() },
            onFailure = { error(it.message) },
        )
    }
}

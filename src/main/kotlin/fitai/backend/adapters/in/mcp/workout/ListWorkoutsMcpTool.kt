package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.WorkoutSummaryResponse
import fitai.backend.adapters.`in`.http.workout.toListHttp
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.queries.workout.ListWorkoutsQuery
import fitai.backend.core.application.queries.workout.ListWorkoutsQueryHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class ListWorkoutsMcpTool(
    private val listWorkouts: ListWorkoutsQueryHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(name = "list_workouts", description = "List the authenticated user's workouts.")
    fun listWorkouts(
        @McpToolParam(description = "Filter by program UUID", required = false) programId: String?,
        @McpToolParam(
            description = "Filter by status: scheduled, in_progress, finished, or skipped; omit for all",
            required = false
        )
        status: String?,
        @McpToolParam(description = "Maximum number of workouts to return, from 1 to 100") limit: Int
    ): List<WorkoutSummaryResponse> {
        val userId = workout.userId()
        val query = ListWorkoutsQuery(
            userId = userId,
            programId = programId?.let { parseMcpUuid(it, "program_id") },
            status = status?.let { listOf(it) },
            sort = "scheduledAt:desc",
            limit = limit.coerceIn(1, 100)
        )
        return listWorkouts.handle(query).fold(
            onSuccess = { workouts -> workouts.map { it.toListHttp() } },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

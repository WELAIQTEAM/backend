package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.workout.SetExecutionRequest
import fitai.backend.adapters.`in`.mcp.parseMcpUuid
import fitai.backend.core.application.commands.workout.UpdateWorkoutSetCommand
import fitai.backend.core.application.commands.workout.WorkoutCommandHandler
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component

@Component
class CorrectWorkoutSetMcpTool(
    private val commands: WorkoutCommandHandler,
    private val workout: WorkoutMcpSupport,
) {
    @McpTool(
        name = "correct_workout_set",
        description = "Correct a recorded set while preserving its plan link. For performed sets: reps requires reps and optionally weight; reps_weight requires both. duration requires duration and optionally distance; distance_duration requires both."
    )
    fun correctWorkoutSet(
        @McpToolParam(description = "UUID of the workout") workoutId: String,
        @McpToolParam(description = "UUID of the recorded set") setId: String,
        @McpToolParam(description = "Set outcome: performed or skipped") outcome: String,
        @McpToolParam(description = "Set kind: working or warmup") setKind: String,
        @McpToolParam(
            description = "Number of repetitions, when applicable",
            required = false
        ) reps: Int?,
        @McpToolParam(
            description = "Weight in kilograms, when applicable",
            required = false
        ) weightKg: java.math.BigDecimal?,
        @McpToolParam(
            description = "Duration in seconds, when applicable",
            required = false
        ) durationSec: Int?,
        @McpToolParam(
            description = "Distance in meters, when applicable",
            required = false
        ) distanceM: java.math.BigDecimal?,
        @McpToolParam(
            description = "Set start time as Unix epoch milliseconds UTC",
            required = false
        ) startedAtMs: Long?,
        @McpToolParam(
            description = "Set finish time as Unix epoch milliseconds UTC",
            required = false
        ) finishedAtMs: Long?
    ): OperationMcpResult {
        val values = SetExecutionRequest(
            outcome,
            null,
            setKind,
            reps,
            weightKg,
            durationSec,
            distanceM,
            startedAtMs,
            finishedAtMs
        )
        val command = UpdateWorkoutSetCommand(
            workout.userId(),
            parseMcpUuid(workoutId, "workout_id"),
            parseMcpUuid(setId, "set_id"),
            values.toValues()
        )

        return commands.updateSet(command).fold(
            onSuccess = { OperationMcpResult("updated") },
            onFailure = { throw IllegalArgumentException(it.message) },
        )
    }
}

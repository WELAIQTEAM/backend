package fitai.backend.core.ports.workout

import fitai.backend.core.application.queries.workout.CompletionPreviewDetail
import fitai.backend.core.application.queries.workout.WorkoutDetail
import java.time.Instant
import java.util.UUID

enum class StartedAtOrder { ASC, DESC }

/** Every lookup is scoped to userId; a foreign workout is indistinguishable from a missing one. */
interface WorkoutReadRepository {
    /** Both start-time bounds are inclusive. */
    fun history(userId: String, from: Instant, to: Instant, limit: Int, offset: Int): List<WorkoutDetail>
    fun list(
        userId: String,
        status: List<String>?,
        limit: Int,
        offset: Int,
        programId: UUID? = null,
        startedAtOrder: StartedAtOrder = StartedAtOrder.DESC,
    ): List<WorkoutDetail>

    fun findById(userId: String, workoutId: UUID): WorkoutDetail?

    /** The preview contains unresolved planned exercises and sets plus pending exercises added outside the plan. */
    fun completionPreview(userId: String, workoutId: UUID): CompletionPreviewDetail?
}

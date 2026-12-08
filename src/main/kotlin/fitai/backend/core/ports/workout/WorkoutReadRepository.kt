package fitai.backend.core.ports.workout

import fitai.backend.core.application.queries.workout.CompletionPreviewDetail
import fitai.backend.core.application.queries.workout.WorkoutDetail
import fitai.backend.core.application.queries.workout.WorkoutSummary
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

enum class ScheduledDateOrder { ASC, DESC }

/** Every lookup is scoped to userId; a foreign workout is indistinguishable from a missing one. */
interface WorkoutReadRepository {
    /** Both start-time bounds are inclusive. */
    fun history(userId: String, from: Instant, to: Instant, limit: Int, offset: Int): List<WorkoutDetail>
    /** Order by scheduledDate in the requested direction (nulls last),
     * startedAt descending (nulls last), then id ascending before applying limit/offset.
     * A user with no workouts receives an empty list, even without a profile.
     */
    fun list(
        userId: String,
        status: List<String>?,
        limit: Int,
        offset: Int,
        programId: UUID? = null,
        scheduledDateOrder: ScheduledDateOrder = ScheduledDateOrder.ASC,
        scheduledFrom: LocalDate? = null,
        scheduledTo: LocalDate? = null,
    ): List<WorkoutDetail>

    fun findById(userId: String, workoutId: UUID): WorkoutDetail?

    /** The preview contains unresolved planned exercises and sets plus pending exercises added outside the plan. */
    fun completionPreview(userId: String, workoutId: UUID): CompletionPreviewDetail?
}

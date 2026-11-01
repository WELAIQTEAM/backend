package fitai.backend.core.ports.workout

import fitai.backend.core.application.queries.workout.CompletionPreviewDetail
import fitai.backend.core.application.queries.workout.WorkoutDetail
import fitai.backend.core.application.queries.workout.WorkoutSummary
import java.time.LocalDate
import java.util.UUID

/** Every lookup is scoped to userId; a foreign workout is indistinguishable from a missing one. */
interface WorkoutReadRepository {
    /** Date bounds are inclusive. Order by scheduledDate descending (nulls last),
     * startedAt descending (nulls last), then id ascending before applying limit/offset.
     * A user with no workouts receives an empty list, even without a profile.
     */
    fun list(
        userId: String,
        status: List<String>?,
        scheduledFrom: LocalDate?,
        scheduledTo: LocalDate?,
        limit: Int,
        offset: Int,
    ): List<WorkoutSummary>

    fun findById(userId: String, workoutId: UUID): WorkoutDetail?

    /** The preview contains unresolved planned exercises and sets plus pending exercises added outside the plan. */
    fun completionPreview(userId: String, workoutId: UUID): CompletionPreviewDetail?
}

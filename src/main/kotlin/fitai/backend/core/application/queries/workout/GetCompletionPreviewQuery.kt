package fitai.backend.core.application.queries.workout

import java.util.UUID

data class GetCompletionPreviewQuery(val userId: String, val workoutId: UUID)

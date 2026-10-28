package fitai.backend.core.application.queries.workout

import java.util.UUID

data class GetWorkoutQuery(val userId: String, val workoutId: UUID)

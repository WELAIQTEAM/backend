package fitai.backend.core.application.queries.workout

import java.time.LocalDate

data class ListWorkoutsQuery(
    val userId: String,
    val status: List<String>? = null,
    val scheduledFrom: LocalDate? = null,
    val scheduledTo: LocalDate? = null,
    val limit: Int = 50,
    val offset: Int = 0,
    val programId: java.util.UUID? = null,
)

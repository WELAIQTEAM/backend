package fitai.backend.core.application.commands.workout

import java.time.LocalDate

data class CreateWorkoutCommand(
    val userId: String,
    val title: String,
    val scheduledDate: LocalDate? = null,
    val startNow: Boolean = false,
)
package fitai.backend.core.application.commands.profile

data class SaveProfileCommand(
    val userId: String,
    val gender: String,
    val weightKg: Int,
    val maxPushUps: Int?,
    val benchPressKg: Int?,
    val squatKg: Int?,
)

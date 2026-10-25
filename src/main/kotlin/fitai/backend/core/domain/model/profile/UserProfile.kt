package fitai.backend.core.domain.model.profile

import fitai.backend.shared.domain.Entity
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult

enum class Gender(val wireValue: String) {
    MALE("male"),
    FEMALE("female");

    companion object {
        fun fromWire(value: String): Gender? = entries.firstOrNull { it.wireValue == value }
    }
}

/** A persisted profile means that the user has completed onboarding. */
class UserProfile(
    id: String,
    val gender: Gender,
    val weightKg: Int,
    val maxPushUps: Int?,
    val benchPressKg: Int?,
    val squatKg: Int?,
) : Entity<String>(id) {
    init {
        require(id.isNotBlank())
        require(weightKg in 20..400)
        require(maxPushUps == null || maxPushUps in 0..1000)
        require(benchPressKg == null || benchPressKg in 0..1000)
        require(squatKg == null || squatKg in 0..1000)
    }

    companion object {
        fun create(
            userId: String,
            gender: String,
            weightKg: Int,
            maxPushUps: Int?,
            benchPressKg: Int?,
            squatKg: Int?,
        ): DomainResult<UserProfile> {
            if (userId.isBlank()) {
                return DomainResult.failure(DomainError("profile.user_id.required", "User ID is required"))
            }
            val parsedGender = Gender.fromWire(gender)
                ?: return DomainResult.failure(DomainError("profile.gender.invalid", "Gender must be male or female"))
            if (weightKg !in 20..400) {
                return DomainResult.failure(DomainError("profile.weight_kg.out_of_range", "Weight must be 20–400 kg"))
            }
            for ((name, value) in listOf(
                "max_push_ups" to maxPushUps,
                "bench_press_kg" to benchPressKg,
                "squat_kg" to squatKg,
            )) {
                if (value != null && value !in 0..1000) {
                    return DomainResult.failure(DomainError("profile.$name.out_of_range", "$name must be 0–1000"))
                }
            }
            return DomainResult.success(
                UserProfile(userId, parsedGender, weightKg, maxPushUps, benchPressKg, squatKg),
            )
        }
    }
}

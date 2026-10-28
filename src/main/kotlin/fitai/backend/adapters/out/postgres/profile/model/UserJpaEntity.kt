package fitai.backend.adapters.out.postgres.profile.model

import fitai.backend.core.domain.model.profile.Gender
import fitai.backend.core.domain.model.profile.UserProfile
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "users")
class UserJpaEntity(
    @field:Id
    @field:Column(name = "id", length = 255, nullable = false)
    var id: String,
    @field:Column(name = "gender", length = 6, nullable = false)
    var gender: String,
    @field:Column(name = "weight_kg", nullable = false)
    var weightKg: Int,
    @field:Column(name = "max_push_ups")
    var maxPushUps: Int?,
    @field:Column(name = "bench_press_kg")
    var benchPressKg: Int?,
    @field:Column(name = "squat_kg")
    var squatKg: Int?,
) {
    protected constructor() : this("", "", 0, null, null, null)

    fun toDomain(): UserProfile = UserProfile(
        id = id,
        gender = Gender.fromWire(gender) ?: error("Invalid gender in users table"),
        weightKg = weightKg,
        maxPushUps = maxPushUps,
        benchPressKg = benchPressKg,
        squatKg = squatKg,
    )

    fun updateFrom(profile: UserProfile) {
        gender = profile.gender.wireValue
        weightKg = profile.weightKg
        maxPushUps = profile.maxPushUps
        benchPressKg = profile.benchPressKg
        squatKg = profile.squatKg
    }

    companion object {
        fun fromDomain(profile: UserProfile) = UserJpaEntity(
            profile.id,
            profile.gender.wireValue,
            profile.weightKg,
            profile.maxPushUps,
            profile.benchPressKg,
            profile.squatKg,
        )
    }
}

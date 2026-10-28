package fitai.backend.core.domain.model.exercise

import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.ValueObject

class ExerciseName private constructor(val value: String) : ValueObject() {
    override fun equalityComponents(): List<Any?> = listOf(value)

    companion object {
        fun create(value: String): DomainResult<ExerciseName> =
            if (value.isEmpty() || value.length > 300) {
                DomainResult.failure(
                    DomainError("exercise.name.invalid", "exercise name length must be 1–300")
                )
            } else {
                DomainResult.success(ExerciseName(value))
            }
    }
}

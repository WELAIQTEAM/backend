package fitai.backend.shared.domain

import java.util.UUID

/** Helpers for constructing expected validation failures. */
object Guard {
    fun notBlank(value: String?, name: String): DomainError? =
        if (value.isNullOrBlank()) required(name) else null

    fun notEmpty(value: Collection<*>?, name: String): DomainError? =
        if (value.isNullOrEmpty()) required(name) else null

    fun nonZero(value: UUID?, name: String): DomainError? =
        if (value == null || value == UUID(0L, 0L)) required(name) else null

    fun <T : Comparable<T>> inRange(value: T?, min: T, max: T, name: String): DomainError? {
        require(min <= max) { "Invalid range for $name" }
        return if (value == null || value < min || value > max) {
            GeneralErrors.outOfRange(name, min, max)
        } else {
            null
        }
    }

    fun first(vararg errors: DomainError?): DomainError? = errors.firstOrNull { it != null }

    private fun required(name: String): DomainError = GeneralErrors.required(name)
}

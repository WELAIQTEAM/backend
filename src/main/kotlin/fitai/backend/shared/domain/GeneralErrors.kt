package fitai.backend.shared.domain

object GeneralErrors {
    fun required(name: String): DomainError = DomainError("value.required", "${field(name)} is required")

    fun invalid(name: String): DomainError = DomainError("value.invalid", "${field(name)} is invalid")

    fun notFound(name: String): DomainError = DomainError("record.not.found", "${field(name)} was not found")

    fun tooSmall(name: String, min: Int): DomainError =
        DomainError("collection.too.small", "${field(name)} must contain at least $min items")

    fun tooLarge(name: String, max: Int): DomainError =
        DomainError("collection.too.large", "${field(name)} must contain at most $max items")

    fun <T : Comparable<T>> outOfRange(name: String, min: T, max: T): DomainError =
        DomainError("value.out.of.range", "${field(name)} must be between $min and $max")

    private fun field(name: String): String {
        require(name.isNotBlank()) { "Field name must not be blank" }
        return name
    }
}

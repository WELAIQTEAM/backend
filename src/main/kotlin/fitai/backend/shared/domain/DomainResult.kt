package fitai.backend.shared.domain

/** Expected business failures are values; unexpected failures remain exceptions. */
sealed interface DomainResult<out T> {
    data class Success<out T>(val value: T) : DomainResult<T>

    data class Failure(val error: DomainError) : DomainResult<Nothing>

    companion object {
        fun <T> success(value: T): DomainResult<T> = Success(value)

        fun failure(error: DomainError): DomainResult<Nothing> = Failure(error)

        fun <T> failure( code: String,  message: String): DomainResult<T> = Failure(DomainError(code, message))
    }
}

inline fun <T, R> DomainResult<T>.map(transform: (T) -> R): DomainResult<R> = when (this) {
    is DomainResult.Success -> DomainResult.Success(transform(value))
    is DomainResult.Failure -> this
}

inline fun <T, R> DomainResult<T>.flatMap(transform: (T) -> DomainResult<R>): DomainResult<R> = when (this) {
    is DomainResult.Success -> transform(value)
    is DomainResult.Failure -> this
}

inline fun <T, R> DomainResult<T>.fold(onSuccess: (T) -> R, onFailure: (DomainError) -> R): R = when (this) {
    is DomainResult.Success -> onSuccess(value)
    is DomainResult.Failure -> onFailure(error)
}

/** Only use when failure is impossible by an already established invariant. */
fun <T> DomainResult<T>.getOrThrow(): T = when (this) {
    is DomainResult.Success -> value
    is DomainResult.Failure -> throw DomainInvariantException(error)
}

package fitai.backend.core.ports.account

fun interface IdentityAccountGateway {
    fun deleteAccount(userId: String): IdentityDeletionResult
}

enum class IdentityDeletionResult {
    /** The provider confirmed deletion or reported that the account was already absent. */
    ABSENT,
    UNCONFIRMED,
}

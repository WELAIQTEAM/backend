package fitai.backend.core.ports.account

interface AccountDeletionRepository {
    fun request(userId: String)
    fun lockPending(userId: String): Boolean
    fun markDeleted(userId: String)
    fun deletionRequested(userId: String): Boolean
    fun eraseData(userId: String)
}

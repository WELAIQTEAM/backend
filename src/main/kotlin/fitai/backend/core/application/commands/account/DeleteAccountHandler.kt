package fitai.backend.core.application.commands.account

import fitai.backend.core.domain.model.account.AccountDeleted
import fitai.backend.core.ports.account.AccountDeletionRepository
import fitai.backend.core.ports.account.IdentityAccountGateway
import fitai.backend.core.ports.account.IdentityDeletionResult
import fitai.backend.shared.application.port.out.DomainEventDispatcher
import fitai.backend.shared.domain.DomainResult
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate

data class DeleteAccountCommand(val userId: String)

@Service
class DeleteAccountHandler(
    private val accountDeletionRepository: AccountDeletionRepository,
    private val identityAccountGateway: IdentityAccountGateway,
    private val transaction: TransactionTemplate,
    private val dispatcher: DomainEventDispatcher,
) {
    fun handle(command: DeleteAccountCommand): DomainResult<Unit> {
        val userId = command.userId
        accountDeletionRepository.request(userId)
        return requireNotNull(transaction.execute {
            if (!accountDeletionRepository.lockPending(userId)) return@execute DomainResult.success(Unit)
            when (identityAccountGateway.deleteAccount(userId)) {
                IdentityDeletionResult.ABSENT -> {
                    dispatcher.dispatch(listOf(AccountDeleted(userId)))
                    accountDeletionRepository.markDeleted(userId)
                    DomainResult.success(Unit)
                }
                IdentityDeletionResult.UNCONFIRMED -> DomainResult.failure(
                    "account.deletion_pending", "Account deletion is pending and will be retried",
                )
            }
        })
    }
}

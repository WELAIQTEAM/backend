package fitai.backend.core.application.commands.account

import fitai.backend.core.ports.account.AccountDeletionRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class EraseAccountDataCommand(val userId: String)

@Service
class EraseAccountDataHandler(private val accountDeletionRepository: AccountDeletionRepository) {
    @Transactional
    fun handle(command: EraseAccountDataCommand) {
        accountDeletionRepository.eraseData(command.userId)
    }
}

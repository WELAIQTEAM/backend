package fitai.backend.adapters.out.postgres.account

import fitai.backend.core.application.commands.account.DeleteAccountCommand
import fitai.backend.core.application.commands.account.DeleteAccountHandler
import fitai.backend.shared.domain.DomainResult
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class AccountDeletionRetryJob(private val jdbc: JdbcTemplate, private val handler: DeleteAccountHandler) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedDelayString = "\${fitai.account-deletion.retry-ms:60000}")
    fun retry() {
        val pending = jdbc.queryForList(
            "select user_id from account_deletions where deleted_at is null and retry_at <= now() order by retry_at limit 100",
            String::class.java,
        )
        for (userId in pending.filterNotNull()) {
            try {
                if (handler.handle(DeleteAccountCommand(userId = userId)) is DomainResult.Success) continue
            } catch (exception: Exception) {
                log.error("Failed to resume account deletion for user {}", userId, exception)
            }
            jdbc.update("update account_deletions set retry_at = now() + interval '1 minute' where user_id = ?", userId)
        }
    }
}

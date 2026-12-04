package fitai.backend.adapters.out.postgres.account

import fitai.backend.core.ports.account.AccountDeletionRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

@Repository
class PostgresAccountDeletionRepository(private val jdbc: JdbcTemplate) : AccountDeletionRepository {
    // This must survive a crash between the remote DELETE and the local outbox commit.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    override fun request(userId: String) {
        jdbc.update("insert into account_deletions(user_id) values (?) on conflict do nothing", userId)
    }

    override fun lockPending(userId: String): Boolean =
        jdbc.queryForObject("select deleted_at is null from account_deletions where user_id = ? for update",
            Boolean::class.java, userId) == true

    override fun markDeleted(userId: String) {
        jdbc.update("update account_deletions set deleted_at = now() where user_id = ?", userId)
    }

    override fun deletionRequested(userId: String) =
        jdbc.queryForObject("select exists(select 1 from account_deletions where user_id = ?)",
            Boolean::class.java, userId) == true

    override fun eraseData(userId: String) {
        jdbc.update("delete from workouts where user_id = ?", userId)
        jdbc.update("delete from progress_exercise_sets where user_id = ?", userId)
        jdbc.update("delete from progress_exercise_workouts where user_id = ?", userId)
        jdbc.update("delete from program_replacements where user_id = ?", userId)
        jdbc.update("delete from training_program_phases where program_id in (select id from training_programs where user_id = ?)", userId)
        jdbc.update("delete from training_programs where user_id = ?", userId)
        jdbc.update("delete from agent_activity where user_id = ?", userId)
        jdbc.update("delete from users where id = ?", userId)
    }
}

package fitai.backend.core.application.commands.agent

import fitai.backend.core.ports.agent.AgentActivityRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

data class RecordAgentActivityCommand(val userId: String, val clientId: String, val seenAt: Instant)

@Service
class RecordAgentActivityHandler(private val agentActivityRepository: AgentActivityRepository) {
    @Transactional
    fun handle(command: RecordAgentActivityCommand) {
        agentActivityRepository.record(command.userId, command.clientId, command.seenAt)
    }
}

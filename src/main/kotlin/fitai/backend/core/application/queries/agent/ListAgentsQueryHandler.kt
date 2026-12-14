package fitai.backend.core.application.queries.agent

import fitai.backend.core.ports.agent.AgentActivityRepository
import org.springframework.stereotype.Service
import java.time.Instant

data class ListAgentsQuery(val userId: String)
data class ConnectedAgent(val clientId: String, val provider: String, val lastSeenAt: Instant)

@Service
class ListAgentsQueryHandler(
    private val agentActivityRepository: AgentActivityRepository,
    private val providers: AgentProviders,
) {
    fun handle(query: ListAgentsQuery): List<ConnectedAgent> =
        agentActivityRepository.lastSeenByClient(query.userId).toSortedMap().map { (clientId, lastSeenAt) ->
            ConnectedAgent(clientId, providers.resolve(clientId), lastSeenAt)
        }
}

package fitai.backend.core.application.queries.agent

import fitai.backend.core.ports.agent.AgentActivityRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.Instant

data class ListAgentsQuery(val userId: String)
data class ConnectedAgent(val clientId: String, val provider: String, val lastSeenAt: Instant)

@Service
class ListAgentsQueryHandler(
    private val agentActivityRepository: AgentActivityRepository,
    @Value("\${fitai.agents.chatgpt-client-ids}") chatgpt: List<String>,
    @Value("\${fitai.agents.claude-client-ids}") claude: List<String>,
    @Value("\${fitai.agents.gemini-client-ids}") gemini: List<String>,
    @Value("\${fitai.agents.grok-client-ids}") grok: List<String>,
    @Value("\${fitai.agents.cursor-client-ids}") cursor: List<String>,
) {
    private val providers = buildMap {
        for ((provider, ids) in mapOf("chatgpt" to chatgpt, "claude" to claude, "gemini" to gemini, "grok" to grok + cursor)) {
            for (id in ids.map(String::trim).filter(String::isNotEmpty)) {
                require(put(id, provider) == null) { "Duplicate agent client ID in configuration" }
            }
        }
    }

    fun handle(query: ListAgentsQuery): List<ConnectedAgent> =
        agentActivityRepository.lastSeenByClient(query.userId).toSortedMap().map { (clientId, lastSeenAt) ->
            ConnectedAgent(clientId, providers[clientId] ?: "other", lastSeenAt)
        }
}

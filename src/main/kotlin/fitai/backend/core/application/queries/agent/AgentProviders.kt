package fitai.backend.core.application.queries.agent

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

@Component
class AgentProviders(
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

    fun resolve(clientId: String): String = providers[clientId] ?: "other"
}

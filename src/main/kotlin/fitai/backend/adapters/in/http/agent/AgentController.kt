package fitai.backend.adapters.`in`.http.agent

import fitai.backend.core.application.queries.agent.ListAgentsQuery
import fitai.backend.core.application.queries.agent.ListAgentsQueryHandler
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.RestController

@RestController
class AgentController(private val handler: ListAgentsQueryHandler) : AgentApi {
    override fun list(jwt: Jwt): AgentsResponse {
        val query = ListAgentsQuery(userId = requireNotNull(jwt.subject))
        return AgentsResponse(handler.handle(query).map { AgentResponse(it.clientId, it.provider, it.lastSeenAt) })
    }
}

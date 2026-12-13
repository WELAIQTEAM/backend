package fitai.backend.adapters.`in`.http.agent

import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant

data class AgentsResponse(val agents: List<AgentResponse>)

data class AgentResponse(
    val clientId: String,
    @field:Schema(allowableValues = ["chatgpt", "claude", "gemini", "grok", "other"])
    val provider: String,
    @field:Schema(description = "Last authenticated MCP request")
    val lastSeenAt: Instant,
)

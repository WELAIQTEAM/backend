package fitai.backend.adapters.`in`.mcp

import fitai.backend.core.application.commands.agent.RecordAgentActivityCommand
import fitai.backend.core.application.commands.agent.RecordAgentActivityHandler
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.filter.OncePerRequestFilter
import java.time.Instant

class McpAgentActivityFilter(private val handler: RecordAgentActivityHandler) : OncePerRequestFilter() {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun shouldNotFilter(request: HttpServletRequest): Boolean =
        request.method != "POST" || request.requestURI != request.contextPath + "/mcp"

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val auth = SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken
        val clientId = auth?.token?.getClaimAsString("client_id")
        val userId = auth?.token?.subject
        if (auth?.isAuthenticated == true && !userId.isNullOrBlank() && !clientId.isNullOrBlank()) {
            try {
                handler.handle(RecordAgentActivityCommand(userId = userId, clientId = clientId, seenAt = Instant.now()))
            } catch (exception: RuntimeException) {
                log.warn("Failed to record MCP activity for POST /mcp", exception)
            }
        }
        chain.doFilter(request, response)
    }
}

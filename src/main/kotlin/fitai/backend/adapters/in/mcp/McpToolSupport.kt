package fitai.backend.adapters.`in`.mcp

import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import java.util.UUID

internal fun currentMcpUserId(): String {
    val authentication = SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken
        ?: error("Authenticated user required")
    return authentication.token.subject?.takeIf { it.isNotBlank() }
        ?: error("Authenticated user required")
}

internal fun parseMcpUuid(value: String, name: String): UUID =
    runCatching { UUID.fromString(value) }.getOrElse { throw IllegalArgumentException("Invalid $name") }

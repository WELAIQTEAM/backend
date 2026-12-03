package fitai.backend.adapters.`in`.http.agent

import fitai.backend.adapters.`in`.http.ErrorResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping

@Tag(name = "Agent connections")
@RequestMapping("/api/v1/me/agents")
interface AgentApi {
    @GetMapping
    @Operation(summary = "List the authenticated user's previously observed MCP clients", responses = [
        ApiResponse(responseCode = "200", content = [Content(schema = Schema(implementation = AgentsResponse::class))]),
        ApiResponse(responseCode = "401", content = [Content(schema = Schema(implementation = ErrorResponse::class))]),
    ])
    fun list(@Parameter(hidden = true) @AuthenticationPrincipal jwt: Jwt): AgentsResponse
}

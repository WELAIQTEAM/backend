package fitai.backend.config.security

import fitai.backend.core.ports.account.AccountDeletionRepository
import org.junit.jupiter.api.Test
import fitai.backend.core.application.commands.agent.RecordAgentActivityHandler
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.web.bind.annotation.RestController

@WebMvcTest(
    controllers = [McpMetadataTest.TestController::class],
    properties = [
        "fitai.auth.issuer=http://192.168.1.113:3001/oidc",
        "fitai.auth.audience=https://api.fitness.local",
        "fitai.auth.mcp-audience=http://localhost:8000/mcp",
    ],
)
@Import(SecurityConfig::class)
class McpMetadataTest {
    @MockitoBean lateinit var accountDeletionRepository: AccountDeletionRepository
    @MockitoBean lateinit var activityHandler: RecordAgentActivityHandler
    @Autowired lateinit var mvc: MockMvc

    @RestController
    class TestController

    @Test
    fun `metadata retains existing fields and advertises scopes`() {
        mvc.perform(get("/.well-known/oauth-protected-resource/mcp").with { request ->
            request.serverName = "localhost"
            request.serverPort = 8000
            request
        })
            .andExpect(status().isOk)
            .andExpect(content().json(
                """{
                    "resource": "http://localhost:8000/mcp",
                    "bearer_methods_supported": ["header"],
                    "tls_client_certificate_bound_access_tokens": true,
                    "authorization_servers": ["http://192.168.1.113:3001/oidc"],
                    "resource_name": "Spring MCP Resource Server",
                    "scopes_supported": ["openid", "profile", "offline_access"]
                }""",
                org.springframework.test.json.JsonCompareMode.STRICT,
            ))
    }
}

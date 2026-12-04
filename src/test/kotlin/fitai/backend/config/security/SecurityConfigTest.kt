package fitai.backend.config.security

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.security.oauth2.jwt.Jwt
import java.time.Instant

class SecurityConfigTest {
    private val issuer = "https://identity.example/oidc"
    private val audience = "https://api.fitness.local"
    private val mcpAudience = "https://api.fitness.local/mcp"
    private val config = SecurityConfig(issuer, audience, mcpAudience)
    private val validator = config.tokenValidator()

    private fun token(
        subject: String = "logto-1",
        tokenIssuer: String = issuer,
        tokenAudience: String = audience,
        tokenType: String = "at+jwt",
        issuedAt: Instant? = Instant.now().minusSeconds(5),
        expiresAt: Instant? = Instant.now().plusSeconds(60),
    ): Jwt {
        val claims = mutableMapOf<String, Any>(
            "iss" to tokenIssuer,
            "sub" to subject,
            "aud" to listOf(tokenAudience),
            "jti" to "test-token-id",
            "client_id" to "test-client-id",
        )
        if (issuedAt != null) claims["iat"] = issuedAt
        if (expiresAt != null) claims["exp"] = expiresAt
        return Jwt.withTokenValue("test")
            .header("alg", "RS256")
            .header("typ", tokenType)
            .claims { it.putAll(claims) }
            .build()
    }

    @Test
    fun `valid issuer audience and required claims are accepted`() {
        assertFalse(validator.validate(token()).hasErrors())
    }

    @Test
    fun `wrong issuer audience or missing claims are rejected`() {
        assertTrue(validator.validate(token(tokenIssuer = "https://other.example")).hasErrors())
        assertTrue(validator.validate(token(tokenAudience = "https://other-api.example")).hasErrors())
        assertTrue(validator.validate(token(subject = "")).hasErrors())
        assertTrue(validator.validate(token(issuedAt = null)).hasErrors())
        assertTrue(validator.validate(token(expiresAt = null)).hasErrors())
    }

    @Test
    fun `API accepts access token type and rejects generic JWT type`() {
        assertFalse(validator.validate(token(tokenType = "at+jwt")).hasErrors())
        assertTrue(validator.validate(token(tokenType = "JWT")).hasErrors())
    }

    @Test
    fun `expired token is rejected`() {
        assertTrue(
            validator.validate(
                token(
                    issuedAt = Instant.now().minusSeconds(120),
                    expiresAt = Instant.now().minusSeconds(60),
                ),
            ).hasErrors(),
        )
    }

    @Test
    fun `MCP access tokens cannot authorize the HTTP account deletion endpoint`() {
        val mcpToken = token(tokenAudience = mcpAudience)
        assertFalse(config.tokenValidator(mcpAudience).validate(mcpToken).hasErrors())
        assertTrue(validator.validate(mcpToken).hasErrors())
    }

    @Test
    fun `MCP tokens require the MCP audience`() {
        val mcpValidator = config.tokenValidator(mcpAudience)
        assertFalse(mcpValidator.validate(token(tokenAudience = mcpAudience)).hasErrors())
        assertTrue(mcpValidator.validate(token()).hasErrors())
        assertTrue(validator.validate(token(tokenAudience = mcpAudience)).hasErrors())
    }
}

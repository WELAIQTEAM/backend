package fitai.backend.config.security

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.core.annotation.Order
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.web.SecurityFilterChain
import org.springaicommunity.mcp.security.server.config.McpServerOAuth2Configurer

@Configuration
class SecurityConfig(
    @Value("\${fitai.auth.issuer}") private val configuredIssuer: String,
    @Value("\${fitai.auth.audience}") private val audience: String,
    @Value("\${fitai.auth.mcp-audience}") private val mcpAudience: String,
) {
    @Bean
    @Order(1)
    fun mcpSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http.securityMatcher("/mcp", "/.well-known/oauth-protected-resource/**")
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                it.requestMatchers("/.well-known/oauth-protected-resource/**").permitAll()
                    .anyRequest().authenticated()
            }
            .with(McpServerOAuth2Configurer.mcpServerOAuth2()) {
                it.authorizationServer(configuredIssuer.trimEnd('/'))
                    .resourcePath("/mcp")
                    .jwtDecoder(createDecoder(mcpAudience))
                    .protectedResourceMetadataCustomizer { metadata ->
                        metadata.authorizationServer(configuredIssuer.trimEnd('/'))
                            .resourceName("Spring MCP Resource Server")
                            .scope("openid")
                            .scope("profile")
                            .scope("offline_access")
                    }
            }
        return http.build()
    }

    @Bean
    @Order(2)
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http.csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                it.requestMatchers("/actuator/health", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/admin/catalog/import").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/me").authenticated()
                    .requestMatchers(HttpMethod.PUT, "/api/v1/me").authenticated()
                    .anyRequest().authenticated()
            }
            .oauth2ResourceServer { it.jwt { jwt -> jwt.decoder(jwtDecoder()) } }
        return http.build()
    }

    @Bean
    fun jwtDecoder(): JwtDecoder = createDecoder(audience)

    private fun createDecoder(expectedAudience: String): JwtDecoder {
        val issuer = configuredIssuer.trimEnd('/')
        val decoder = NimbusJwtDecoder.withJwkSetUri("$issuer/jwks")
            .jwsAlgorithm(SignatureAlgorithm.RS256)
            .jwsAlgorithm(SignatureAlgorithm.ES384)
            .build()
        decoder.setJwtValidator(tokenValidator(expectedAudience))
        return decoder
    }

    fun tokenValidator(expectedAudience: String = audience): OAuth2TokenValidator<Jwt> {
        val issuer = configuredIssuer.trimEnd('/')
        val requiredClaims = OAuth2TokenValidator<Jwt> { jwt ->
            if (jwt.subject.isNullOrBlank() || jwt.issuedAt == null || jwt.expiresAt == null ||
                expectedAudience !in jwt.audience.orEmpty()
            ) {
                OAuth2TokenValidatorResult.failure(OAuth2Error("invalid_token", "Required token claims are invalid", null))
            } else {
                OAuth2TokenValidatorResult.success()
            }
        }
        // Logto API access tokens use typ=at+jwt, not the generic typ=JWT.
        val accessToken = JwtValidators.createAtJwtValidator()
            .issuer(issuer)
            .audience(expectedAudience)
            .build()
        return DelegatingOAuth2TokenValidator(accessToken, requiredClaims)
    }
}

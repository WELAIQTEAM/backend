package fitai.backend.config.security

import fitai.backend.core.ports.account.AccountDeletionRepository
import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.adapters.`in`.mcp.McpAgentActivityFilter
import fitai.backend.core.application.commands.agent.RecordAgentActivityHandler
import org.springframework.security.web.access.intercept.AuthorizationFilter
import tools.jackson.databind.ObjectMapper
import org.springframework.http.MediaType
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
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
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler
import java.time.Instant
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.web.SecurityFilterChain
import org.springaicommunity.mcp.security.server.config.McpServerOAuth2Configurer

@Configuration
class SecurityConfig @Autowired constructor(
    @Value("\${fitai.auth.issuer}") private val configuredIssuer: String,
    @Value("\${fitai.auth.audience}") private val audience: String,
    @Value("\${fitai.auth.mcp-audience}") private val mcpAudience: String,
    @Value("\${fitai.auth.log-failures:false}") private val logAuthFailures: Boolean = false,
) {
    private val log = LoggerFactory.getLogger(SecurityConfig::class.java)

    @Bean
    @Order(1)
    fun mcpSecurityFilterChain(
        http: HttpSecurity,
        activityHandler: RecordAgentActivityHandler,
        accountDeletionRepository: AccountDeletionRepository,
    ): SecurityFilterChain {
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
                    .jwtDecoder(createDecoder(mcpAudience, accountDeletionRepository))
                    .protectedResourceMetadataCustomizer { metadata ->
                        metadata.authorizationServer(configuredIssuer.trimEnd('/'))
                            .resourceName("Spring MCP Resource Server")
                            .scope("openid")
                            .scope("profile")
                            .scope("offline_access")
                    }
            }
        http.addFilterAfter(McpAgentActivityFilter(activityHandler), AuthorizationFilter::class.java)
        return http.build()
    }

    @Bean
    @Order(2)
    fun securityFilterChain(http: HttpSecurity, objectMapper: ObjectMapper, jwtDecoder: JwtDecoder): SecurityFilterChain {
        http.csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests {
                it.requestMatchers("/error", "/actuator/health", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/admin/catalog/import").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/me").authenticated()
                    .requestMatchers(HttpMethod.PUT, "/api/v1/me").authenticated()
                    .anyRequest().authenticated()
            }
            .oauth2ResourceServer { resource ->
                resource.jwt { jwt -> jwt.decoder(jwtDecoder) }
                resource.accessDeniedHandler { request, response, exception ->
                    BearerTokenAccessDeniedHandler().handle(request, response, exception)
                    if (request.requestURI.startsWith("/api/")) {
                        response.contentType = MediaType.APPLICATION_JSON_VALUE
                        objectMapper.writeValue(response.writer, ErrorResponse("auth.forbidden", "Access denied"))
                    }
                }
                resource.authenticationEntryPoint { request, response, exception ->
                    if (logAuthFailures) {
                        val bearerPresent = request.getHeader("Authorization")?.startsWith("Bearer ", ignoreCase = true) == true
                        log.warn("Authentication failed: method={} path={} bearer_present={} error_type={}",
                            request.method, request.requestURI, bearerPresent, exception.javaClass.simpleName)
                    }
                    BearerTokenAuthenticationEntryPoint().commence(request, response, exception)
                    if (request.requestURI.startsWith("/api/")) {
                        response.contentType = MediaType.APPLICATION_JSON_VALUE
                        objectMapper.writeValue(response.writer, ErrorResponse("auth.unauthenticated", "Authentication required"))
                    }
                }
            }
        return http.build()
    }

    @Bean
    fun jwtDecoder(accountDeletionRepository: AccountDeletionRepository): JwtDecoder = createDecoder(audience, accountDeletionRepository)

    private fun createDecoder(expectedAudience: String, accountDeletionRepository: AccountDeletionRepository): JwtDecoder {
        val issuer = configuredIssuer.trimEnd('/')
        val decoder = NimbusJwtDecoder.withJwkSetUri("$issuer/jwks")
            .jwsAlgorithm(SignatureAlgorithm.RS256)
            .jwsAlgorithm(SignatureAlgorithm.ES384)
            .build()
        decoder.setJwtValidator(tokenValidator(expectedAudience))
        return JwtDecoder { token ->
            try {
                decoder.decode(token).also { jwt ->
                    if (accountDeletionRepository.deletionRequested(requireNotNull(jwt.subject))) {
                        throw BadJwtException("Account deletion requested")
                    }
                }
            } catch (exception: JwtException) {
                if (logAuthFailures) {
                    log.warn("JWT rejected: error_type={} (check token format, signature and JWKS availability; claim failures are logged separately)",
                        exception.javaClass.simpleName)
                }
                throw exception
            }
        }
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
        val validator = DelegatingOAuth2TokenValidator(accessToken, requiredClaims)
        return OAuth2TokenValidator { jwt ->
            val result = validator.validate(jwt)
            if (logAuthFailures && result.hasErrors()) {
                val now = Instant.now()
                log.warn("JWT claims rejected: issuer_matches={} audience_matches={} subject_present={} issued_at_present={} expires_at_present={} expired={} access_token_type={} expected_issuer={} expected_audience={}",
                    jwt.issuer?.toString()?.trimEnd('/') == issuer, expectedAudience in jwt.audience.orEmpty(),
                    !jwt.subject.isNullOrBlank(), jwt.issuedAt != null, jwt.expiresAt != null,
                    jwt.expiresAt?.isBefore(now) == true, jwt.headers["typ"] == "at+jwt", issuer, expectedAudience)
            }
            result
        }
    }
}

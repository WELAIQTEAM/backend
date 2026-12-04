package fitai.backend.adapters.out.logto

import fitai.backend.core.ports.account.IdentityAccountGateway
import fitai.backend.core.ports.account.IdentityDeletionResult
import org.slf4j.LoggerFactory
import org.springframework.web.client.ResourceAccessException
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import tools.jackson.databind.JsonNode
import java.time.Duration

@Component
class LogtoIdentityAccountGateway(
    @Value("\${fitai.auth.issuer}") issuer: String,
    @Value("\${LOGTO_MANAGEMENT_ENDPOINT:}") endpoint: String,
    @Value("\${LOGTO_MANAGEMENT_RESOURCE:https://default.logto.app/api}") private val resource: String,
    @Value("\${LOGTO_MANAGEMENT_CLIENT_ID:}") private val clientId: String,
    @Value("\${LOGTO_MANAGEMENT_CLIENT_SECRET:}") private val clientSecret: String,
) : IdentityAccountGateway {
    private val client = RestClient.builder()
        .baseUrl(endpoint.ifBlank { issuer.trimEnd('/').removeSuffix("/oidc") }.trimEnd('/'))
        .requestFactory(SimpleClientHttpRequestFactory().apply {
            setConnectTimeout(Duration.ofSeconds(5))
            setReadTimeout(Duration.ofSeconds(10))
        })
        .build()

    private val log = LoggerFactory.getLogger(javaClass)

    override fun deleteAccount(userId: String): IdentityDeletionResult = try {
        deleteInLogto(userId)
        IdentityDeletionResult.ABSENT
    } catch (exception: ResourceAccessException) {
        log.warn("Logto unavailable during account deletion", exception)
        IdentityDeletionResult.UNCONFIRMED
    } catch (exception: LogtoRequestFailed) {
        log.warn("Logto rejected account deletion: {}", exception.message)
        IdentityDeletionResult.UNCONFIRMED
    }

    private fun deleteInLogto(userId: String) {
        val token = managementToken()
        client.delete().uri("/api/users/{id}", userId)
            .headers { it.setBearerAuth(token) }
            .exchange { _, response ->
                val status = response.statusCode.value()
                if (status == 204) return@exchange
                if (status == 404 && response.headers.contentType?.isCompatibleWith(MediaType.APPLICATION_JSON) == true) {
                    val code = response.bodyTo(JsonNode::class.java)?.get("code")?.stringValue()
                    if (code == "entity.not_found") return@exchange
                }
                throw LogtoRequestFailed("delete", status)
            }
    }

    private fun managementToken(): String {
        check(clientId.isNotBlank() && clientSecret.isNotBlank()) { "Logto management credentials are missing" }
        val form = LinkedMultiValueMap<String, String>().apply {
            add("grant_type", "client_credentials")
            add("scope", "all")
            add("resource", resource)
        }
        return requireNotNull(client.post().uri("/oidc/token")
            .headers { it.setBasicAuth(clientId, clientSecret) }
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .exchange { _, response ->
                if (!response.statusCode.is2xxSuccessful) throw LogtoRequestFailed("token", response.statusCode.value())
                val value = response.bodyTo(JsonNode::class.java)?.get("access_token")
                check(value != null && value.isString && value.stringValue().isNotBlank()) { "Missing Logto access token" }
                value.stringValue()
            })
    }
}

private class LogtoRequestFailed(operation: String, status: Int) : RuntimeException("$operation returned HTTP $status")

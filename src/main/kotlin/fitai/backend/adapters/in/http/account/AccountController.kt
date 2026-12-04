package fitai.backend.adapters.`in`.http.account

import fitai.backend.core.application.commands.account.DeleteAccountCommand
import fitai.backend.core.application.commands.account.DeleteAccountHandler
import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.shared.domain.fold
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.RestController

@RestController
class AccountController(private val deleteAccountHandler: DeleteAccountHandler) : AccountApi {
    override fun delete(jwt: Jwt): ResponseEntity<Any> {
        val query = DeleteAccountCommand(userId = requireNotNull(jwt.subject))
        return deleteAccountHandler.handle(query).fold(
            onSuccess = { ResponseEntity.accepted().build() },
            onFailure = { ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ErrorResponse(it)) },
        )
    }
}

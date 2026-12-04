package fitai.backend.adapters.`in`.events

import fitai.backend.adapters.out.events.AccountDeletedMapper
import fitai.backend.core.application.commands.account.EraseAccountDataCommand
import fitai.backend.core.application.commands.account.EraseAccountDataHandler
import fitai.backend.shared.application.port.out.EventMessage
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
class AccountDeletedMessageHandler(
    private val handler: EraseAccountDataHandler,
    private val objectMapper: ObjectMapper,
) : LocalEventHandler {
    override val eventTypes = setOf(AccountDeletedMapper.TYPE)
    override fun handle(message: EventMessage) {
        val userId = objectMapper.readTree(message.payload).get("user_id")
        require(userId != null && userId.isString && userId.stringValue().isNotBlank())
        handler.handle(EraseAccountDataCommand(userId = userId.stringValue()))
    }
}

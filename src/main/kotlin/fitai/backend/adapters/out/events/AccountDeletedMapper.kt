package fitai.backend.adapters.out.events

import fitai.backend.core.domain.model.account.AccountDeleted
import fitai.backend.shared.application.port.out.DomainEventMapper
import fitai.backend.shared.domain.DomainEvent
import org.springframework.stereotype.Component

@Component
class AccountDeletedMapper : DomainEventMapper {
    override val eventClass = AccountDeleted::class
    override val eventType = TYPE
    override fun payload(event: DomainEvent) = mapOf("user_id" to (event as AccountDeleted).userId)

    companion object {
        const val TYPE = "account.deleted"
    }
}

package fitai.backend.core.domain.model.account

import fitai.backend.shared.domain.DomainEvent

class AccountDeleted(val userId: String) : DomainEvent()

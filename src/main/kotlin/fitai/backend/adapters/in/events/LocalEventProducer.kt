package fitai.backend.adapters.`in`.events

import fitai.backend.shared.application.port.out.EventMessage
import fitai.backend.shared.application.port.out.EventProducer
import org.springframework.stereotype.Component

interface LocalEventHandler {
    val eventTypes: Set<String>
    fun handle(message: EventMessage)
}

/** All local subscribers must succeed; retries may deliver the same event again. */
@Component
class LocalEventProducer(private val handlers: List<LocalEventHandler>) : EventProducer {
    override fun produce(message: EventMessage) {
        val subscribers = handlers.filter { message.eventType in it.eventTypes }
        check(subscribers.isNotEmpty()) { "No local subscribers for event type ${message.eventType}" }
        subscribers.forEach { it.handle(message) }
    }
}

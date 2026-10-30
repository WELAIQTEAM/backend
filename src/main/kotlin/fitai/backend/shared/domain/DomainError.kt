package fitai.backend.shared.domain

data class DomainError(val code: String, val message: String, val metadata: Map<String, String> = emptyMap()) {
    init {
        require(code.isNotBlank()) { "Error code must not be blank" }
        require(message.isNotBlank()) { "Error message must not be blank" }
    }
}

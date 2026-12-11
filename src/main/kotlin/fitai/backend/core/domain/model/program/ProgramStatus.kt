package fitai.backend.core.domain.model.program

import com.fasterxml.jackson.annotation.JsonValue

enum class ProgramStatus(@get:JsonValue val wireValue: String) {
    DRAFT("draft"),
    ACTIVE("active"),
    CLOSED("closed"),
    // Still accepted by list filters for compatibility.
    SCHEDULED("scheduled"),
}

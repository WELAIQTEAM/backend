package fitai.backend.core.domain.model.profile

enum class Gender(val wireValue: String) {
    MALE("male"),
    FEMALE("female");

    companion object {
        fun fromWire(value: String): Gender? = entries.firstOrNull { it.wireValue == value }
    }
}
package fitai.backend.core.domain.model.exercise

enum class MuscleProfileKind(val wireValue: String) {
    OVERVIEW("overview"), DETAIL("detail");

    companion object {
        fun fromWire(value: String): MuscleProfileKind? = entries.firstOrNull { it.wireValue == value }
    }
}
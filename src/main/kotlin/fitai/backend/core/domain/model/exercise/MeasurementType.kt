package fitai.backend.core.domain.model.exercise

enum class MeasurementType(val wireValue: String) {
    REPS("reps"),
    REPS_WEIGHT("reps_weight"),
    DURATION("duration"),
    DISTANCE_DURATION("distance_duration");

    companion object {
        fun fromWire(value: String): MeasurementType? = entries.firstOrNull { it.wireValue == value }
    }
}

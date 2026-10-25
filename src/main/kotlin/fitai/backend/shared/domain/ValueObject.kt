package fitai.backend.shared.domain

/** Kotlin data classes are the preferred value objects; use this for non-data classes. */
abstract class ValueObject {
    protected abstract fun equalityComponents(): List<Any?>

    final override fun equals(other: Any?): Boolean =
        this === other || (other != null && javaClass == other.javaClass &&
            equalityComponents() == (other as ValueObject).equalityComponents())

    final override fun hashCode(): Int = equalityComponents().hashCode()
}

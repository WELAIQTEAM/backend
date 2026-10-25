package fitai.backend.shared.domain

/** Identity is stable for the entire lifetime of an entity. */
abstract class Entity<ID : Any>(val id: ID) {
    final override fun equals(other: Any?): Boolean =
        this === other || (other != null && javaClass == other.javaClass && id == (other as Entity<*>).id)

    final override fun hashCode(): Int = 31 * javaClass.hashCode() + id.hashCode()
}

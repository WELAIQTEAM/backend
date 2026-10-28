package fitai.backend.adapters.out.postgres.profile

import fitai.backend.adapters.out.postgres.profile.model.UserJpaEntity
import fitai.backend.core.domain.model.profile.Gender
import fitai.backend.core.domain.model.profile.UserProfile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class UserJpaEntityTest {
    @Test
    fun `entity maps onboarding fields to and from domain`() {
        val domain = UserProfile("logto-1", Gender.FEMALE, 65, 18, null, 70)

        val entity = UserJpaEntity.fromDomain(domain)
        val restored = entity.toDomain()

        assertEquals("logto-1", entity.id)
        assertEquals("female", entity.gender)
        assertEquals(Gender.FEMALE, restored.gender)
        assertEquals(65, restored.weightKg)
        assertEquals(18, restored.maxPushUps)
        assertNull(restored.benchPressKg)
        assertEquals(70, restored.squatKg)
    }

    @Test
    fun `updating entity replaces optional strengths`() {
        val entity = UserJpaEntity.fromDomain(UserProfile("logto-1", Gender.MALE, 78, 20, 60, 80))

        entity.updateFrom(UserProfile("logto-1", Gender.FEMALE, 65, null, null, null))

        assertEquals("female", entity.gender)
        assertEquals(65, entity.weightKg)
        assertNull(entity.maxPushUps)
        assertNull(entity.benchPressKg)
        assertNull(entity.squatKg)
    }
}

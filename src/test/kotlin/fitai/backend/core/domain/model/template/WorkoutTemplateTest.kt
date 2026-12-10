package fitai.backend.core.domain.model.template

import fitai.backend.shared.domain.getOrThrow
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class WorkoutTemplateTest {
    @Test
    fun `detaching any number of entries keeps groups with at least two remaining members`() {
        val group = UUID.randomUUID()
        val otherGroup = UUID.randomUUID()
        val catalogId = UUID.randomUUID()
        val otherPair = List(2) { TemplateExercise(catalogId, supersetId = otherGroup) }
        for (size in 2..6) {
            val members = List(size) { TemplateExercise(catalogId, supersetId = group) }
            val template = WorkoutTemplate(UUID.randomUUID(), UUID.randomUUID(), "Session", members + otherPair)
            for (count in 0..size) {
                val detached = members.take(count).map { it.templateExerciseId }
                val plan = template.customizeStart(emptyList(), null, emptyList(), detached).getOrThrow()
                val remainingGroup = group.takeIf { size - count >= 2 }
                val expected = members.map { it.copy(supersetId = if (it.templateExerciseId in detached) null else remainingGroup) }
                assertEquals(expected + otherPair, plan.exercises, "size=$size detached=$count")
                assertEquals(members + otherPair, template.exercises)
            }
        }
    }

    @Test
    fun `set positions are scoped to the template entry and actual catalog exercise`() {
        val defaults = listOf(TemplateSet(reps = 8), TemplateSet(reps = 6), TemplateSet(reps = 5))
        val exercise = TemplateExercise(exerciseId = UUID.randomUUID(), sets = defaults)
        val duplicate = exercise.copy(templateExerciseId = UUID.randomUUID())
        val template = WorkoutTemplate(UUID.randomUUID(), UUID.randomUUID(), "Upper", listOf(duplicate, exercise))
        val results = mapOf(
            PreviousSetKey(exercise.templateExerciseId, exercise.exerciseId, 0) to TemplateSet(reps = 10),
            PreviousSetKey(exercise.templateExerciseId, exercise.exerciseId, 2) to TemplateSet(reps = 4),
            PreviousSetKey(exercise.templateExerciseId, exercise.exerciseId, 3) to TemplateSet(reps = 1),
            PreviousSetKey(duplicate.templateExerciseId, UUID.randomUUID(), 0) to TemplateSet(reps = 2),
        )
        val plan = template.withPreviousSets(results)
        assertEquals(defaults, plan.exercises.first().sets)
        assertEquals(listOf(10, 6, 4), plan.exercises.last().sets.map { it.reps })
        assertEquals(defaults, template.exercises.last().sets)
    }
}

package fitai.backend.core.domain.model.template

import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class WorkoutTemplateTest {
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

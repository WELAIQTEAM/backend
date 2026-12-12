package fitai.backend.adapters.`in`.http.workouthistory

import fitai.backend.core.application.queries.catalog.ExerciseDetailView
import fitai.backend.core.application.queries.catalog.ExerciseMuscleView
import fitai.backend.core.application.queries.workout.*
import fitai.backend.shared.domain.DomainResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.springframework.security.oauth2.jwt.Jwt
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

class WorkoutHistoryControllerTest {
    @Test
    fun `history returns actual exercise and recorded values and identifies skipped exercises`() {
        val handler = mock(ListWorkoutHistoryQueryHandler::class.java)
        val controller = WorkoutHistoryController(handler)
        val plannedId = UUID.randomUUID()
        val actualId = UUID.randomUUID()
        val planId = UUID.randomUUID()
        val start = Instant.ofEpochMilli(1000)
        val end = Instant.ofEpochMilli(2000)
        val set = SetExecutionDetail(UUID.randomUUID(), null, "performed", 0, "working", 8, BigDecimal("60"), null, null, null, null)
        val performed = ExerciseExecutionDetail(UUID.randomUUID(), planId, actualId, "performed", 0, null, listOf(set))
        val skipped = ExerciseExecutionDetail(UUID.randomUUID(), planId, null, "skipped", 1, null, emptyList())
        val actualMuscle = ExerciseMuscleView(7, "primary", BigDecimal("75"))
        val plannedMuscle = ExerciseMuscleView(8, "secondary", BigDecimal("25"))
        fun exercise(id: UUID, name: String, muscle: ExerciseMuscleView) = ExerciseDetailView(id, name, 1, "reps_weight", null, null, null, null, null, null, listOf(muscle))
        val workout = WorkoutDetail(WorkoutSummary(UUID.randomUUID(), "Workout", start, end, null, UUID.randomUUID(), UUID.randomUUID()),
            listOf(PlannedExerciseDetail(planId, plannedId, 0, null, emptyList())), listOf(performed, skipped),
            listOf(exercise(plannedId, "Planned", plannedMuscle), exercise(actualId, "Actual", actualMuscle)))
        `when`(handler.handle(ListWorkoutHistoryQuery("user", start, end, 100, 0))).thenReturn(DomainResult.success(listOf(workout)))
        val jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user").build()

        val response = (controller.list(jwt, 1000, 2000, 100, 0).body as List<*>).single() as WorkoutHistoryResponse
        assertEquals(actualId, response.exercises[0].exerciseId)
        assertEquals("Actual", response.exercises[0].name)
        assertEquals(listOf(actualMuscle), response.exercises[0].muscles)
        assertEquals(BigDecimal("60"), response.exercises[0].sets.single().weightKg)
        assertEquals(8, response.exercises[0].sets.single().reps)
        assertEquals(plannedId, response.exercises[1].exerciseId)
        assertEquals("skipped", response.exercises[1].outcome)
        assertEquals(listOf(plannedMuscle), response.exercises[1].muscles)
    }
}

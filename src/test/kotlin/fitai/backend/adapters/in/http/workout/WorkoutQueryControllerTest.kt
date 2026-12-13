package fitai.backend.adapters.`in`.http.workout

import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.core.application.queries.workout.GetCompletionPreviewQueryHandler
import fitai.backend.core.application.queries.workout.GetWorkoutQueryHandler
import fitai.backend.core.ports.catalog.CatalogReadRepository
import fitai.backend.core.ports.workout.WorkoutReadRepository
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.security.oauth2.jwt.Jwt
import java.util.UUID
import kotlin.test.assertEquals

class WorkoutQueryControllerTest {
    @Test
    fun `missing workout and completion preview return the documented error`() {
        val repository = mock(WorkoutReadRepository::class.java)
        val controller = WorkoutController(
            request = MockHttpServletRequest(),
            commands = mock(),
            deleteWorkoutHandler = mock(),
            listWorkouts = mock(),
            getWorkout = GetWorkoutQueryHandler(repository, mock(CatalogReadRepository::class.java)),
            getCompletionPreview = GetCompletionPreviewQueryHandler(repository),
            createWorkoutCommandHandler = mock(),
            removePlannedExerciseHandler = mock(),
            previewReplacementHandler = mock(),
            replacePlannedExerciseHandler = mock(),
            changeExerciseRestHandler = mock(),
        )
        val jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user").build()
        val workoutId = UUID.randomUUID()

        for (response in listOf(controller.get(jwt, workoutId), controller.completionPreview(jwt, workoutId))) {
            assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
            assertEquals(ErrorResponse("workout.not_found", "Workout not found"), response.body)
        }
        verify(repository).findById("user", workoutId)
        verify(repository).completionPreview("user", workoutId)
    }
}

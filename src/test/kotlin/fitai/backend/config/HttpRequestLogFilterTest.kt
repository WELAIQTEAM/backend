package fitai.backend.config

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletResponse
import fitai.backend.adapters.`in`.http.workout.WorkoutHttpAdvice
import fitai.backend.adapters.`in`.http.workout.WorkoutHttpException
import fitai.backend.shared.domain.DomainError
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import java.nio.charset.StandardCharsets

@ExtendWith(OutputCaptureExtension::class)
class HttpRequestLogFilterTest {
    @Test
    fun `logs workout domain error code alongside response status`(output: CapturedOutput) {
        val request = MockHttpServletRequest("POST", "/api/v1/workouts/id/finish")
        val response = MockHttpServletResponse()

        HttpRequestLogFilter().doFilter(request, response, FilterChain { rawRequest, rawResponse ->
            val result = WorkoutHttpAdvice().domainFailure(
                WorkoutHttpException(DomainError("workout.completion.empty", "Empty workout cannot be finished")),
                rawRequest as MockHttpServletRequest,
            )
            (rawResponse as HttpServletResponse).status = result.statusCode.value()
        })

        assertTrue(output.out.contains("-> 422"))
        assertTrue(output.out.contains("errorCode=workout.completion.empty"))
    }

    @Test
    fun `active workout conflict contains metadata in the shared error response`() {
        val id = "a5b3e6d8-50c5-4a77-85af-0c8b59d8012c"
        val response = WorkoutHttpAdvice().domainFailure(
            WorkoutHttpException(DomainError("workout.already_in_progress", "Finish the current workout", mapOf("workoutId" to id))),
            MockHttpServletRequest(),
        )
        assertEquals(409, response.statusCode.value())
        assertEquals("workout.already_in_progress", response.body?.code)
        assertEquals(mapOf("workoutId" to id), response.body?.meta)
    }

    @Test
    fun `logs invalid workout request exception type`(output: CapturedOutput) {
        val request = MockHttpServletRequest("POST", "/api/v1/workouts/id/finish")
        val response = MockHttpServletResponse()

        HttpRequestLogFilter().doFilter(request, response, FilterChain { rawRequest, rawResponse ->
            val result = WorkoutHttpAdvice().invalidInput(IllegalArgumentException(), rawRequest as MockHttpServletRequest)
            (rawResponse as HttpServletResponse).status = result.statusCode.value()
        })

        assertTrue(output.out.contains("errorCode=workout.request.invalid.IllegalArgumentException"))
    }

    @Test
    fun `logs method URL and final status`(output: CapturedOutput) {
        val request = MockHttpServletRequest("GET", "/api/v1/exercises")
        request.queryString = "limit=2"
        val response = MockHttpServletResponse()

        HttpRequestLogFilter().doFilter(request, response, FilterChain { _, rawResponse ->
            (rawResponse as HttpServletResponse).status = 404
        })

        assertTrue(output.out.contains("HTTP GET /api/v1/exercises?limit=2 -> 404"))
    }

    @Test
    fun `logs JSON body only when enabled`(output: CapturedOutput) {
        val request = MockHttpServletRequest("POST", "/api/v1/workouts")
        request.contentType = "application/json"
        request.setContent("{\"title\":\"Strength\"}".toByteArray(StandardCharsets.UTF_8))
        val response = MockHttpServletResponse()

        HttpRequestLogFilter(logBody = true).doFilter(request, response, FilterChain { rawRequest, _ ->
            rawRequest.inputStream.readAllBytes()
        })

        assertTrue(output.out.contains("body={\"title\":\"Strength\"}"))
    }
}

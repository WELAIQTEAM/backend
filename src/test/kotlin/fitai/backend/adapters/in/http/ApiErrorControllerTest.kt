package fitai.backend.adapters.`in`.http

import jakarta.servlet.RequestDispatcher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.mock.web.MockHttpServletRequest

@ExtendWith(OutputCaptureExtension::class)
class ApiErrorControllerTest {
    @Test
    fun `unexpected exception is logged with context but omitted from response`(output: CapturedOutput) {
        val request = MockHttpServletRequest("GET", "/error")
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 500)
        request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, "/api/v1/workout-history")
        request.setAttribute(RequestDispatcher.ERROR_EXCEPTION, IllegalStateException("database failure detail"))

        val result = ApiErrorController().error(request)

        assertEquals(500, result.statusCode.value())
        assertEquals(ErrorResponse("http.internal_error", "Internal server error"), result.body)
        assertTrue(output.out.contains("path=/api/v1/workout-history status=500"))
        assertTrue(output.out.contains("IllegalStateException: database failure detail"))
        assertTrue(output.out.contains("ApiErrorControllerTest"))
    }
}

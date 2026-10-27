package fitai.backend.config

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletResponse
import org.junit.jupiter.api.Assertions.assertTrue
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

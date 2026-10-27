package fitai.backend.config

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.util.ContentCachingRequestWrapper
import org.springframework.web.filter.OncePerRequestFilter
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class HttpRequestLogFilter(
    @Value("\${fitai.http.log-body:false}") private val logBody: Boolean = false,
) : OncePerRequestFilter() {
    private val log = LoggerFactory.getLogger(HttpRequestLogFilter::class.java)
    private val maxLoggedBodyChars = 16_384

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val startedAt = System.nanoTime()
        val url = request.requestURI + (request.queryString?.let { "?$it" } ?: "")
        val requestToUse = if (logBody && request.contentType?.startsWith("application/json") == true) {
            ContentCachingRequestWrapper(request, maxLoggedBodyChars)
        } else {
            request
        }
        var status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR
        try {
            filterChain.doFilter(requestToUse, response)
            status = response.status
        } finally {
            val durationMs = (System.nanoTime() - startedAt) / 1_000_000
            if (requestToUse is ContentCachingRequestWrapper) {
                val body = requestToUse.contentAsByteArray
                    .toString(Charset.forName(requestToUse.characterEncoding))
                    .take(maxLoggedBodyChars)
                log.info("HTTP {} {} body={} -> {} ({} ms)", request.method, url, body, status, durationMs)
            } else {
                log.info("HTTP {} {} -> {} ({} ms)", request.method, url, status, durationMs)
            }
        }
    }
}

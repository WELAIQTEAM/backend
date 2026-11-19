package fitai.backend.adapters.`in`.http

import jakarta.servlet.RequestDispatcher
import jakarta.servlet.http.HttpServletRequest
import org.slf4j.LoggerFactory
import org.springframework.boot.webmvc.error.ErrorController
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** Handles errors forwarded by the servlet container, including unmapped routes. */
@RestController
class ApiErrorController : ErrorController {
    private val log = LoggerFactory.getLogger(ApiErrorController::class.java)

    @RequestMapping("/error")
    fun error(request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        val status = (request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) as? Int) ?: 500
        if (status >= 500) {
            val originalUri = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI) as? String ?: request.requestURI
            val exception = request.getAttribute(RequestDispatcher.ERROR_EXCEPTION) as? Throwable
            log.error("Unhandled HTTP error: method={} path={} status={}", request.method, originalUri, status, exception)
        }
        val (code, detail) = when (status) {
            404 -> "http.not_found" to "Resource not found"
            405 -> "http.method_not_allowed" to "Method not allowed"
            400 -> "http.request.invalid" to "Invalid request"
            403 -> "auth.forbidden" to "Access denied"
            else -> if (status in 400..499) "http.request.failed" to "Request failed" else "http.internal_error" to "Internal server error"
        }
        return ResponseEntity.status(HttpStatus.resolve(status) ?: HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ErrorResponse(code, detail))
    }
}

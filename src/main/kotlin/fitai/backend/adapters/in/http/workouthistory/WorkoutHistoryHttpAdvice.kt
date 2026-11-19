package fitai.backend.adapters.`in`.http.workouthistory

import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.config.HttpRequestLogFilter
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

@RestControllerAdvice(assignableTypes = [WorkoutHistoryController::class])
class WorkoutHistoryHttpAdvice {
    @ExceptionHandler(MissingServletRequestParameterException::class, MethodArgumentTypeMismatchException::class)
    fun invalidInput(exception: Exception, request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        request.setAttribute(HttpRequestLogFilter.ERROR_CODE_ATTRIBUTE, "workout.request.invalid.${exception.javaClass.simpleName}")
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
            .body(ErrorResponse("workout.request.invalid", "Invalid workout request"))
    }
}

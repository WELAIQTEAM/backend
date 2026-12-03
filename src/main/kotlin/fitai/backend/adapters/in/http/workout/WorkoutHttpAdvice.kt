package fitai.backend.adapters.`in`.http.workout

import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.shared.domain.DomainError
import fitai.backend.config.HttpRequestLogFilter
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

@RestControllerAdvice(assignableTypes = [WorkoutController::class])
class WorkoutHttpAdvice {
    @ExceptionHandler(WorkoutHttpException::class)
    fun domainFailure(exception: WorkoutHttpException, request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        return workoutErrorResponse(request, status(exception.error), exception.error)
    }

    @ExceptionHandler(
        IllegalArgumentException::class,
        MethodArgumentTypeMismatchException::class,
        MissingServletRequestParameterException::class,
        HttpMessageNotReadableException::class,
        MethodArgumentNotValidException::class,
    )
    fun invalidInput(exception: Exception, request: HttpServletRequest): ResponseEntity<ErrorResponse> {
        request.setAttribute(HttpRequestLogFilter.ERROR_CODE_ATTRIBUTE, "workout.request.invalid.${exception.javaClass.simpleName}")
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT).body(ErrorResponse("workout.request.invalid", "Invalid workout request"))
    }

    private fun status(error: DomainError): HttpStatus = when {
        error.code.endsWith(".not_found") || error.code in setOf("workout.superset.missing", "workout.superset.exercise_missing") -> HttpStatus.NOT_FOUND
        error.code.endsWith(".invalid") || error.code in setOf(
            "workout.superset.too_small", "workout.superset.set_count", "workout.superset.duplicate", "workout.superset.not_adjacent",
            "workout.completion.empty", "workout.user_id.required", "workout.correction.no_performed_set", "workout.exercise_order.superset",
            "workout.correction.incomplete_plan", "workout.set.wrong_plan", "workout.set.replacement_plan",
            "workout.time.before_start", "workout.target.negative_or_inverted", "workout.target.measurement_type",
            "workout.actual.negative", "workout.actual.measurement_type", "workout.actual.not_performed",
        ) -> HttpStatus.UNPROCESSABLE_CONTENT
        else -> HttpStatus.CONFLICT
    }
}

internal fun workoutErrorResponse(request: HttpServletRequest, status: HttpStatus, error: DomainError): ResponseEntity<ErrorResponse> {
    request.setAttribute(HttpRequestLogFilter.ERROR_CODE_ATTRIBUTE, error.code)
    return ResponseEntity.status(status).body(ErrorResponse(error))
}

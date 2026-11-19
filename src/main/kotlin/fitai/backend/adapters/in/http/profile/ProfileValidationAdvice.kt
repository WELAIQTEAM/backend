package fitai.backend.adapters.`in`.http.profile

import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.shared.domain.DomainError
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice(assignableTypes = [ProfileController::class])
class ProfileValidationAdvice {
    @ExceptionHandler(ProfileHttpException::class)
    fun profileError(ex: ProfileHttpException): ResponseEntity<ErrorResponse> =
        ResponseEntity.status(ex.status).body(ErrorResponse(ex.error))

    @ExceptionHandler(MethodArgumentNotValidException::class, HttpMessageNotReadableException::class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    fun invalidInput(ex: Exception): ErrorResponse = ErrorResponse("profile.request.invalid", "Invalid profile input")
}

class ProfileHttpException(val status: HttpStatus, val error: DomainError) : RuntimeException(error.message)

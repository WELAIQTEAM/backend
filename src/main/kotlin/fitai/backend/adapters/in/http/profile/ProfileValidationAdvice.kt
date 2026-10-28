package fitai.backend.adapters.`in`.http.profile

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
    fun profileError(ex: ProfileHttpException): ResponseEntity<ProfileErrorResponse> =
        ResponseEntity.status(ex.status).body(ProfileErrorResponse(ex.message))

    @ExceptionHandler(MethodArgumentNotValidException::class, HttpMessageNotReadableException::class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
    fun invalidInput(ex: Exception): ProfileErrorResponse = ProfileErrorResponse("Invalid profile input")
}

class ProfileHttpException(val status: HttpStatus, override val message: String) : RuntimeException(message)

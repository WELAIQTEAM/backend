package fitai.backend.adapters.`in`.http.program

import fitai.backend.adapters.`in`.http.ErrorResponse
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MissingRequestHeaderException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

@RestControllerAdvice(assignableTypes = [ProgramController::class, fitai.backend.adapters.`in`.http.template.TemplateController::class])
class ProgramHttpAdvice {
    @ExceptionHandler(HttpMessageNotReadableException::class, MethodArgumentTypeMismatchException::class, MissingRequestHeaderException::class)
    fun invalidInput() = ResponseEntity.unprocessableContent().body(ErrorResponse("program.request.invalid", "Invalid program request"))
}

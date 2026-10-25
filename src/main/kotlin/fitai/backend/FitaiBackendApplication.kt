package fitai.backend

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class FitaiBackendApplication

fun main(args: Array<String>) {
    runApplication<FitaiBackendApplication>(*args)
}

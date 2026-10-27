package fitai.backend.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

@Configuration(proxyBeanMethods = false)
class WorkoutCommandConfig {
    @Bean
    fun workoutClock(): Clock = Clock.systemUTC()
}

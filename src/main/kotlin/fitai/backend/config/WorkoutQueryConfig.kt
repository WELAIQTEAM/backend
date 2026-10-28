package fitai.backend.config

import fitai.backend.core.application.queries.workout.GetCompletionPreviewQueryHandler
import fitai.backend.core.application.queries.workout.GetWorkoutQueryHandler
import fitai.backend.core.application.queries.workout.ListWorkoutsQueryHandler
import fitai.backend.core.ports.workout.WorkoutReadRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration(proxyBeanMethods = false)
class WorkoutQueryConfig {
    @Bean
    fun listWorkoutsQuery(workouts: WorkoutReadRepository) = ListWorkoutsQueryHandler(workouts)

    @Bean
    fun getWorkoutQuery(workouts: WorkoutReadRepository) = GetWorkoutQueryHandler(workouts)

    @Bean
    fun getCompletionPreviewQuery(workouts: WorkoutReadRepository) = GetCompletionPreviewQueryHandler(workouts)
}

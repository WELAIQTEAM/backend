package fitai.backend.config

import fitai.backend.core.application.queries.workout.GetCompletionPreviewQuery
import fitai.backend.core.application.queries.workout.GetWorkoutQuery
import fitai.backend.core.application.queries.workout.ListWorkoutsQuery
import fitai.backend.core.ports.workout.WorkoutReadRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration(proxyBeanMethods = false)
class WorkoutQueryConfig {
    @Bean
    fun listWorkoutsQuery(workouts: WorkoutReadRepository) = ListWorkoutsQuery(workouts)

    @Bean
    fun getWorkoutQuery(workouts: WorkoutReadRepository) = GetWorkoutQuery(workouts)

    @Bean
    fun getCompletionPreviewQuery(workouts: WorkoutReadRepository) = GetCompletionPreviewQuery(workouts)
}

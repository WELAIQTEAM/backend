package fitai.backend.adapters.`in`.http.progress

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.ObjectMapper
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "WORKOUT_INTEGRATION_DB_URL", matches = "jdbc:postgresql:.*")
@Transactional
class ProgressApiIntegrationTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var mapper: ObjectMapper

    private val user = "progress-${UUID.randomUUID()}"
    private val program = UUID.randomUUID()

    @BeforeEach
    fun createProgram() {
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", user)
        jdbc.update("insert into training_programs(id, user_id, title, duration_weeks) values (?, ?, 'Program', 1)", program, user)
    }

    private fun workout(): UUID {
        val id = UUID.randomUUID()
        jdbc.update("insert into workout_templates(id, program_id, title, exercises) values (?, ?, 'Workout', '[]') on conflict do nothing", program, program)
        jdbc.update("insert into workouts(id, user_id, program_id, template_id, title, started_at) values (?, ?, ?, ?, 'Workout', now())", id, user, program, program)
        return id
    }

    @Test
    fun `progress returns charts paginated sets and an all time record scoped by user`() {
        val exerciseId = UUID.randomUUID()
        val firstWorkout = workout()
        val secondWorkout = workout()
        val recordId = UUID.randomUUID()
        val firstAt = Timestamp.from(Instant.now().minusSeconds(300))
        val secondAt = Timestamp.from(Instant.now().minusSeconds(120))
        jdbc.update("insert into exercise_categories(id, name) values (919096, 'Progress API')")
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919096, 'Bench Press', 'reps_weight')", exerciseId)
        for ((workoutId, at, value) in listOf(Triple(firstWorkout, firstAt, 60), Triple(secondWorkout, secondAt, 70))) {
            jdbc.update("insert into progress_exercise_workouts(user_id, workout_id, exercise_id, workout_started_at, metric_type, metric_value, lifted_volume_kg) values (?, ?, ?, ?, 'weight', ?, ?)", user, workoutId, exerciseId, at, value, value * 8)
            jdbc.update("""insert into progress_exercise_sets(set_id,user_id,workout_id,exercise_id,workout_title,workout_started_at,exercise_position,set_position,set_kind,weight_kg,reps,metric_type,metric_value)
                values (?,?,?,?,?,?,0,0,'working',?,8,'weight',?)""", if (workoutId == secondWorkout) recordId else UUID.randomUUID(), user, workoutId, exerciseId, "Workout", at, value, value)
        }
        fun request(path: String) = get(path).with(jwt().jwt { it.subject(user) }).param("period", "week")
        mvc.perform(request("/api/v1/progress/summary"))
            .andExpect(status().isOk).andExpect(jsonPath("$.total_lifted_kg").value(1040))
            .andExpect(jsonPath("$.best_progress[0].exercise_id").value(exerciseId.toString()))
        mvc.perform(request("/api/v1/progress/exercises"))
            .andExpect(status().isOk).andExpect(jsonPath("$.items[0].chart.length()").value(2))
            .andExpect(jsonPath("$.items[0].change.absolute").value(10))
        mvc.perform(request("/api/v1/progress/exercises/$exerciseId"))
            .andExpect(status().isOk).andExpect(jsonPath("$.workout_count").value(2))
            .andExpect(jsonPath("$.personal_best.set_id").value(recordId.toString()))
        val first = mvc.perform(request("/api/v1/progress/exercises/$exerciseId/sets").param("limit", "1"))
            .andExpect(status().isOk).andExpect(jsonPath("$.items[0].set_id").value(recordId.toString())).andReturn()
        val cursor = mapper.readTree(first.response.contentAsByteArray).get("next_cursor").asString()
        mvc.perform(request("/api/v1/progress/exercises/$exerciseId/sets").param("limit", "1").param("cursor", cursor))
            .andExpect(status().isOk).andExpect(jsonPath("$.items[0].workout_id").value(firstWorkout.toString()))
        mvc.perform(get("/api/v1/progress/exercises").with(jwt().jwt { it.subject("other") }).param("period", "week"))
            .andExpect(status().isOk).andExpect(jsonPath("$.items.length()").value(0))
        mvc.perform(request("/api/v1/progress/exercises").param("limit", "0"))
            .andExpect(status().isUnprocessableContent).andExpect(jsonPath("$.code").value("progress.request.invalid"))
    }

    @Test
    fun `exercise pagination preserves period and rejects foreign cursors`() {
        val now = Instant.now().minusSeconds(60)
        jdbc.update("insert into exercise_categories(id, name) values (919097, 'Progress pagination')")
        val exercises = List(3) { UUID.randomUUID() }
        exercises.forEachIndexed { index, id ->
            jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919097, ?, 'reps')", id, "Exercise $index")
            jdbc.update("insert into progress_exercise_workouts(user_id, workout_id, exercise_id, workout_started_at, metric_type, metric_value, lifted_volume_kg) values (?, ?, ?, ?, 'reps', ?, 0)",
                user, workout(), id, Timestamp.from(now.minusSeconds(index.toLong())), index + 1)
        }
        val first = mvc.perform(get("/api/v1/progress/exercises").with(jwt().jwt { it.subject(user) }).param("period", "week").param("limit", "1"))
            .andExpect(status().isOk).andExpect(jsonPath("$.items[0].exercise_id").value(exercises[0].toString())).andReturn()
        val cursor = mapper.readTree(first.response.contentAsByteArray).get("next_cursor").asString()
        mvc.perform(get("/api/v1/progress/exercises").with(jwt().jwt { it.subject(user) }).param("period", "week").param("limit", "1").param("cursor", cursor))
            .andExpect(status().isOk).andExpect(jsonPath("$.items[0].exercise_id").value(exercises[1].toString()))
        mvc.perform(get("/api/v1/progress/exercises").with(jwt().jwt { it.subject("other") }).param("period", "week").param("limit", "1").param("cursor", cursor))
            .andExpect(status().isUnprocessableContent)
    }

    @Test
    fun `four actual chart points are preserved and record may be outside the selected period`() {
        val exerciseId = UUID.randomUUID()
        val recordId = UUID.randomUUID()
        jdbc.update("insert into exercise_categories(id, name) values (919098, 'Progress records')")
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919098, 'Squat', 'reps_weight')", exerciseId)
        val oldWorkout = workout()
        val oldAt = Timestamp.from(Instant.now().minusSeconds(90L * 24 * 60 * 60))
        jdbc.update("""insert into progress_exercise_sets(set_id,user_id,workout_id,exercise_id,workout_title,workout_started_at,exercise_position,set_position,set_kind,weight_kg,reps,metric_type,metric_value)
            values (?,?,?,?,?,?,0,0,'working',100,5,'weight',100)""", recordId, user, oldWorkout, exerciseId, "Old", oldAt)
        repeat(4) { index ->
            jdbc.update("insert into progress_exercise_workouts(user_id, workout_id, exercise_id, workout_started_at, metric_type, metric_value, lifted_volume_kg) values (?, ?, ?, ?, 'weight', ?, 100)",
                user, workout(), exerciseId, Timestamp.from(Instant.now().minusSeconds(300L - index * 30)), 40 + index)
        }
        mvc.perform(get("/api/v1/progress/exercises/$exerciseId").with(jwt().jwt { it.subject(user) }).param("period", "week"))
            .andExpect(status().isOk).andExpect(jsonPath("$.chart.length()").value(4))
            .andExpect(jsonPath("$.workout_count").value(4))
            .andExpect(jsonPath("$.personal_best.set_id").value(recordId.toString()))
        repeat(4) { index ->
            jdbc.update("insert into progress_exercise_workouts(user_id, workout_id, exercise_id, workout_started_at, metric_type, metric_value, lifted_volume_kg) values (?, ?, ?, ?, 'weight', ?, 100)",
                user, workout(), exerciseId, Timestamp.from(Instant.now().minusSeconds(120L - index * 20)), 44 + index)
        }
        mvc.perform(get("/api/v1/progress/exercises/$exerciseId").with(jwt().jwt { it.subject(user) }).param("period", "week"))
            .andExpect(status().isOk).andExpect(jsonPath("$.chart.length()").value(5))
            .andExpect(jsonPath("$.chart[0].value").value(40)).andExpect(jsonPath("$.chart[4].value").value(47))
        mvc.perform(get("/api/v1/progress/exercises/${UUID.randomUUID()}").with(jwt().jwt { it.subject(user) }).param("period", "week"))
            .andExpect(status().isNotFound).andExpect(jsonPath("$.code").value("progress.exercise.not_found"))
    }
    companion object {
        @JvmStatic @DynamicPropertySource fun datasource(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { System.getenv("WORKOUT_INTEGRATION_DB_URL") }
        }
    }
}

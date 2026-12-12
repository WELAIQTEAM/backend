package fitai.backend.adapters.`in`.http.workouthistory

import fitai.backend.config.OpenApiConfig
import fitai.backend.core.application.queries.workout.ListWorkoutHistoryQuery
import fitai.backend.core.application.queries.workout.ListWorkoutHistoryQueryHandler
import fitai.backend.core.application.queries.workout.WorkoutDetail
import fitai.backend.core.application.queries.workout.WorkoutSummary
import fitai.backend.core.application.queries.workout.ExerciseExecutionDetail
import fitai.backend.core.application.queries.catalog.ExerciseDetailView
import fitai.backend.core.application.queries.catalog.ExerciseMuscleView
import fitai.backend.shared.domain.DomainError
import fitai.backend.shared.domain.DomainResult
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import jakarta.servlet.ServletException
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springdoc.core.configuration.SpringDocConfiguration
import org.springdoc.core.properties.SpringDocConfigProperties
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.ImportAutoConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Instant
import java.math.BigDecimal
import java.util.UUID

@WebMvcTest(WorkoutHistoryController::class)
@AutoConfigureMockMvc(addFilters = false)
@Import(OpenApiConfig::class)
@ImportAutoConfiguration(SpringDocConfiguration::class, SpringDocConfigProperties::class, SpringDocWebMvcConfiguration::class)
class WorkoutHistoryApiTest {
    @Autowired lateinit var mvc: MockMvc
    @MockitoBean lateinit var history: ListWorkoutHistoryQueryHandler

    @Test
    fun `interface supplies routing parameter names and defaults`() {
        val jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user").build()
        SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(jwt)
        try {
            `when`(history.handle(ListWorkoutHistoryQuery("user", Instant.ofEpochMilli(1000), Instant.ofEpochMilli(2000), 50, 0)))
                .thenReturn(DomainResult.success(emptyList()))
            mvc.perform(get("/api/v1/workout-history").param("started_from_ms", "1000").param("started_to_ms", "2000"))
                .andExpect(status().isOk).andExpect(jsonPath("$.length()").value(0))
            verify(history).handle(ListWorkoutHistoryQuery("user", Instant.ofEpochMilli(1000), Instant.ofEpochMilli(2000), 50, 0))
        } finally {
            SecurityContextHolder.clearContext()
        }
    }

    @Test
    fun `response includes exercise muscles in snake case`() {
        val exerciseId = UUID.randomUUID()
        val workout = WorkoutDetail(
            WorkoutSummary(UUID.randomUUID(), "Workout", Instant.ofEpochMilli(1000), Instant.ofEpochMilli(1500), null, UUID.randomUUID(), UUID.randomUUID()),
            emptyList(), listOf(ExerciseExecutionDetail(UUID.randomUUID(), null, exerciseId, "performed", 0, null, emptyList())),
            listOf(ExerciseDetailView(exerciseId, "Press", 1, "reps", null, null, null, null, null, null,
                listOf(ExerciseMuscleView(7, "overview", BigDecimal("75"))))),
        )
        val jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user").build()
        SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(jwt)
        try {
            val query = ListWorkoutHistoryQuery("user", Instant.ofEpochMilli(1000), Instant.ofEpochMilli(2000), 50, 0)
            `when`(history.handle(query)).thenReturn(DomainResult.success(listOf(workout)))
            mvc.perform(get("/api/v1/workout-history").param("started_from_ms", "1000").param("started_to_ms", "2000"))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$[0].exercises[0].muscles[0].muscle_id").value(7))
                .andExpect(jsonPath("$[0].exercises[0].muscles[0].profile_kind").value("overview"))
                .andExpect(jsonPath("$[0].exercises[0].muscles[0].display_percentage").value(75))
        } finally {
            SecurityContextHolder.clearContext()
        }
    }

    @Test
    fun `query failure is returned as invalid request`() {
        val jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user").build()
        SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(jwt)
        try {
            val query = ListWorkoutHistoryQuery("user", Instant.ofEpochMilli(1000), Instant.ofEpochMilli(2000), 101, 0)
            `when`(history.handle(query)).thenReturn(DomainResult.failure(DomainError("workout.limit.invalid", "Invalid limit", mapOf("max" to "100"))))
            mvc.perform(get("/api/v1/workout-history").param("started_from_ms", "1000")
                .param("started_to_ms", "2000").param("limit", "101"))
                .andExpect(status().isUnprocessableContent)
                .andExpect(jsonPath("$.code").value("workout.limit.invalid"))
                .andExpect(jsonPath("$.detail").value("Invalid limit"))
                .andExpect(jsonPath("$.meta.max").value("100"))
        } finally {
            SecurityContextHolder.clearContext()
        }
    }

    @Test
    fun `invalid request parameters use the common error response`() {
        mvc.perform(get("/api/v1/workout-history").param("started_from_ms", "invalid").param("started_to_ms", "2000"))
            .andExpect(status().isUnprocessableContent)
            .andExpect(jsonPath("$.code").value("workout.request.invalid"))
            .andExpect(jsonPath("$.meta").isEmpty)
    }

    @Test
    fun `out of range time is rejected without invoking the query`() {
        val jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user").build()
        SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(jwt)
        try {
            mvc.perform(get("/api/v1/workout-history").param("started_from_ms", "-1").param("started_to_ms", "2000"))
                .andExpect(status().isUnprocessableContent)
                .andExpect(jsonPath("$.code").value("workout.request.invalid"))
            org.mockito.Mockito.verifyNoInteractions(history)
        } finally {
            SecurityContextHolder.clearContext()
        }
    }

    @Test
    fun `unexpected illegal argument from handler is not classified as invalid input`() {
        val jwt = Jwt.withTokenValue("token").header("alg", "none").subject("user").build()
        SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(jwt)
        try {
            val query = ListWorkoutHistoryQuery("user", Instant.ofEpochMilli(1000), Instant.ofEpochMilli(2000), 50, 0)
            `when`(history.handle(query)).thenThrow(IllegalArgumentException("unexpected failure"))
            assertThrows<ServletException> {
                mvc.perform(get("/api/v1/workout-history").param("started_from_ms", "1000").param("started_to_ms", "2000"))
            }
        } finally {
            SecurityContextHolder.clearContext()
        }
    }

    @Test
    fun `interface supplies OpenAPI operation`() {
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.paths['/api/v1/workout-history'].get.summary").value("List finished workouts by start time"))
            .andExpect(jsonPath("$.paths['/api/v1/workout-history'].get.responses['422'].content['application/json'].schema['\$ref']").value("#/components/schemas/ErrorResponse"))
    }
}

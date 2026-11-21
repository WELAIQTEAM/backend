package fitai.backend.adapters.`in`.mcp.progress

import fitai.backend.core.application.queries.progress.*
import fitai.backend.shared.domain.DomainResult
import io.modelcontextprotocol.common.McpTransportContext
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.ai.mcp.annotation.spring.SyncMcpAnnotationProviders
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import java.math.BigDecimal
import java.util.UUID

class ProgressMcpToolsTest {
    private val summary = Mockito.mock(GetProgressSummaryQueryHandler::class.java)
    private val exercises = Mockito.mock(ListExerciseProgressQueryHandler::class.java)
    private val detail = Mockito.mock(GetExerciseProgressQueryHandler::class.java)
    private val sets = Mockito.mock(ListExerciseSetsQueryHandler::class.java)
    private val tools = ProgressMcpTools(summary, exercises, detail, sets)
    private val specs = SyncMcpAnnotationProviders.statelessToolSpecifications(listOf(tools))
    private val range = ProgressRange(1L, 100L)

    @AfterEach fun clearAuthentication() = SecurityContextHolder.clearContext()
    private fun authenticate(user: String = "user") {
        val jwt = Jwt.withTokenValue("token").header("alg", "none").subject(user).build()
        SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(jwt)
    }
    private fun call(name: String, args: Map<String, Any>) = specs.single { it.tool().name() == name }.callHandler()
        .apply(McpTransportContext.EMPTY, CallToolRequest(name, args, null))

    @Test
    fun `registered tools expose documented required and optional arguments`() {
        assertEquals(setOf("get_progress_summary", "list_exercise_progress", "get_exercise_progress", "list_exercise_progress_sets"),
            specs.map { it.tool().name() }.toSet())
        for (method in ProgressMcpApi::class.java.declaredMethods.filter { it.isAnnotationPresent(McpTool::class.java) }) {
            val impl = ProgressMcpTools::class.java.getDeclaredMethod(method.name, *method.parameterTypes)
            method.parameters.zip(impl.parameters).forEach { (api, implementation) ->
                val expected = api.getAnnotation(McpToolParam::class.java)
                val actual = implementation.getAnnotation(McpToolParam::class.java)
                assertNotNull(expected)
                assertNotNull(actual)
                assertEquals(expected.description, actual.description)
                assertEquals(expected.required, actual.required)
            }
        }
        val exerciseSchema = specs.single { it.tool().name() == "list_exercise_progress" }.tool().inputSchema()
        assertEquals(setOf("period"), (exerciseSchema["required"] as List<*>).toSet())
        assertEquals(setOf("period", "limit", "cursor"), (exerciseSchema["properties"] as Map<*, *>).keys)
    }

    @Test
    fun `mcp uses authenticated user and forwards cursor to the same queries as http`() {
        authenticate()
        val summaryQuery = GetProgressSummaryQuery("user", "week")
        Mockito.`when`(summary.handle(summaryQuery)).thenReturn(DomainResult.success(
            ProgressSummary("week", range, BigDecimal.TEN, null, emptyList(), emptyList())))
        val pageQuery = ListExerciseProgressQuery("user", "week", 20, "opaque")
        Mockito.`when`(exercises.handle(pageQuery)).thenReturn(DomainResult.success(ProgressPage("week", range, emptyList(), "next")))
        val exerciseId = UUID.randomUUID()
        val detailQuery = GetExerciseProgressQuery("user", "week", exerciseId)
        val recordSet = UUID.randomUUID()
        Mockito.`when`(detail.handle(detailQuery)).thenReturn(DomainResult.success(ExerciseProgressDetail(
            "week", range, exerciseId, "Bench Press", null, MetricView("weight", "kg"), BigDecimal("60"), BigDecimal("70"),
            ProgressChange(BigDecimal.TEN, BigDecimal("16.67")), emptyList(), 2,
            PersonalBest(UUID.randomUUID(), recordSet, 90, null, BigDecimal("70"), BigDecimal("70"), 8, null, null),
        )))
        val setQuery = ListExerciseSetsQuery("user", "week", exerciseId, 5, "cursor")
        Mockito.`when`(sets.handle(setQuery)).thenReturn(DomainResult.success(ProgressPage("week", range, emptyList(), null)))

        assertNotEquals(true, call("get_progress_summary", mapOf("period" to "week")).isError)
        val page = call("list_exercise_progress", mapOf("period" to "week", "cursor" to "opaque"))
        assertNotEquals(true, page.isError)
        assertTrue(page.content().toString().contains("next"))
        val detailResult = call("get_exercise_progress", mapOf("exerciseId" to exerciseId.toString(), "period" to "week"))
        assertNotEquals(true, detailResult.isError)
        assertTrue(detailResult.content().toString().contains(recordSet.toString()))
        assertNotEquals(true, call("list_exercise_progress_sets", mapOf("exerciseId" to exerciseId.toString(), "period" to "week", "limit" to 5, "cursor" to "cursor")).isError)
        Mockito.verify(summary).handle(summaryQuery)
        Mockito.verify(exercises).handle(pageQuery)
        Mockito.verify(detail).handle(detailQuery)
        Mockito.verify(sets).handle(setQuery)
    }

    @Test
    fun `unknown exercise invalid id and unauthenticated calls produce tool errors`() {
        authenticate()
        val id = UUID.randomUUID()
        Mockito.`when`(detail.handle(GetExerciseProgressQuery("user", "week", id)))
            .thenReturn(DomainResult.failure("progress.exercise.not_found", "Exercise was not found"))
        val missing = call("get_exercise_progress", mapOf("exerciseId" to id.toString(), "period" to "week"))
        assertEquals(true, missing.isError)
        assertTrue(missing.content().toString().contains("progress.exercise.not_found"))
        assertEquals(true, call("get_exercise_progress", mapOf("exerciseId" to "not-a-uuid", "period" to "week")).isError)
        SecurityContextHolder.clearContext()
        assertEquals(true, call("get_progress_summary", mapOf("period" to "week")).isError)
    }
}

package fitai.backend.adapters.`in`.mcp.workout

import org.junit.jupiter.api.Test
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider
import kotlin.reflect.full.valueParameters
import kotlin.reflect.jvm.kotlinFunction
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WorkoutMcpSchemaTest {
    private val methods = ClassPathScanningCandidateComponentProvider(true)
        .findCandidateComponents(javaClass.packageName)
        .flatMap { Class.forName(it.beanClassName).declaredMethods.toList() }
        .filter { it.isAnnotationPresent(McpTool::class.java) }

    @Test
    fun `additional exercises use the single workout exercise tool`() {
        val toolNames = methods.mapNotNull { it.getAnnotation(McpTool::class.java)?.name }.toSet()
        assertTrue("add_workout_exercise" in toolNames)
        assertTrue("record_planned_workout_set" in toolNames)
        assertTrue("select_workout_exercise" !in toolNames)
        val restTool = methods.single { it.getAnnotation(McpTool::class.java)?.name == "change_workout_exercise_rest" }
        assertEquals(3, restTool.parameterCount)
    }

    @Test
    fun `all workout tool parameters have descriptions and required flags matching nullability`() {
        for (method in methods) {
            val parameters = assertNotNull(method.kotlinFunction).valueParameters
            method.parameters.zip(parameters).forEach { (parameter, kotlinParameter) ->
                val annotation = assertNotNull(parameter.getAnnotation(McpToolParam::class.java))
                assertTrue(annotation.description.isNotBlank(), parameter.name)
                assertEquals(!kotlinParameter.type.isMarkedNullable, annotation.required, parameter.name)
            }
        }
    }
}

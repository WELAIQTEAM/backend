package fitai.backend.adapters.`in`.mcp.workout

import org.junit.jupiter.api.Test
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WorkoutMcpSchemaTest {
    @Test
    fun `all tool parameters have matching descriptions and required flags on interface and implementation`() {
        val methods = WorkoutMcpApi::class.java.declaredMethods.filter { it.isAnnotationPresent(McpTool::class.java) }
        assertTrue(methods.isNotEmpty())
        for (method in methods) {
            val implementation = WorkoutMcpTools::class.java.getDeclaredMethod(method.name, *method.parameterTypes)
            method.parameters.zip(implementation.parameters).forEach { (api, impl) ->
                val apiParam = assertNotNull(api.getAnnotation(McpToolParam::class.java), "${method.name}: ${api.name}")
                val implParam = assertNotNull(impl.getAnnotation(McpToolParam::class.java), "${method.name}: ${impl.name}")
                assertTrue(apiParam.description.isNotBlank(), "${method.name}: ${api.name}")
                assertEquals(apiParam.description, implParam.description)
                assertEquals(apiParam.required, implParam.required)
            }
        }
    }
}

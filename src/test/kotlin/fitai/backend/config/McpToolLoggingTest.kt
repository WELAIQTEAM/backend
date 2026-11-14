package fitai.backend.config

import io.modelcontextprotocol.common.McpTransportContext
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.spring.SyncMcpAnnotationProviders
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@ExtendWith(OutputCaptureExtension::class)
class McpToolLoggingTest {
    class Tools {
        @McpTool(name = "test_success")
        fun success(): String = "ok"

        @McpTool(name = "test_failure")
        fun failure(): String = throw IllegalArgumentException("Empty workout cannot be finished")
    }

    @Configuration(proxyBeanMethods = false)
    class TestConfig {
        @Bean
        fun toolSpecs(): List<SyncToolSpecification> = SyncMcpAnnotationProviders.statelessToolSpecifications(listOf(Tools()))
    }

    @Test
    fun `logs actual annotated tool success and error results`(output: CapturedOutput) {
        AnnotationConfigApplicationContext().use { context ->
            context.register(McpToolLogging::class.java, TestConfig::class.java)
            context.refresh()
            @Suppress("UNCHECKED_CAST")
            val specs = context.getBean("toolSpecs") as List<SyncToolSpecification>
            fun call(name: String): CallToolResult = specs.single { it.tool().name() == name }.callHandler()
                .apply(McpTransportContext.EMPTY, CallToolRequest(name, emptyMap(), null))

            assertTrue(call("test_success").isError != true)
            assertTrue(call("test_failure").isError == true)
            assertTrue(output.out.contains("MCP tool=test_success -> success"))
            assertTrue(output.out.contains("MCP tool=test_failure -> error"))
            assertTrue(output.out.contains("Empty workout cannot be finished"))
        }
    }

    @Test
    fun `logs and propagates exceptions`(output: CapturedOutput) {
        val original = IllegalStateException("failed")
        val tool = io.modelcontextprotocol.spec.McpSchema.Tool.builder("test_exception", mapOf("type" to "object")).build()
        val spec = SyncToolSpecification(tool) { _, _ -> throw original }
        @Suppress("UNCHECKED_CAST")
        val wrapped = McpToolLogging().postProcessAfterInitialization(listOf(spec), "toolSpecs") as List<SyncToolSpecification>
        val thrown = assertThrows(IllegalStateException::class.java) {
            wrapped.single().callHandler().apply(McpTransportContext.EMPTY, CallToolRequest("test_exception", emptyMap(), null))
        }
        assertSame(original, thrown)
        assertTrue(output.out.contains("MCP tool=test_exception -> error"))
        assertTrue(output.out.contains("exception=IllegalStateException detail=failed"))
    }
}

package fitai.backend.config

import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification
import io.modelcontextprotocol.spec.McpSchema.TextContent
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.config.BeanPostProcessor
import org.springframework.stereotype.Component

/** Wraps the stateless MCP tool specifications produced by Spring AI. */
@Component
class McpToolLogging : BeanPostProcessor {
    private val log = LoggerFactory.getLogger(McpToolLogging::class.java)

    override fun postProcessAfterInitialization(bean: Any, beanName: String): Any {
        if (bean !is List<*> || bean.isEmpty() || bean.any { it !is SyncToolSpecification }) return bean
        return bean.map { wrap(it as SyncToolSpecification) }
    }

    private fun wrap(spec: SyncToolSpecification): SyncToolSpecification =
        SyncToolSpecification(spec.tool()) { context, request ->
            val name = spec.tool().name()
            val started = System.nanoTime()
            try {
                val result = spec.callHandler().apply(context, request)
                val duration = (System.nanoTime() - started) / 1_000_000
                if (result.isError == true) {
                    val detail = result.content().filterIsInstance<TextContent>().joinToString(" ") { it.text() }
                    log.warn("MCP tool={} -> error ({} ms) detail={}", name, duration, clean(detail))
                } else {
                    log.info("MCP tool={} -> success ({} ms)", name, duration)
                }
                result
            } catch (exception: Exception) {
                val duration = (System.nanoTime() - started) / 1_000_000
                log.warn("MCP tool={} -> error ({} ms) exception={} detail={}", name, duration,
                    exception.javaClass.simpleName, clean(exception.message ?: ""))
                throw exception
            }
        }

    private fun clean(value: String): String = value.replace(Regex("[\\r\\n\\t]+"), " ").take(1000)
}

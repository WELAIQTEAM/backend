package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.adapters.`in`.http.ErrorResponse
import fitai.backend.shared.domain.DomainResult
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
import tools.jackson.databind.json.JsonMapper

private val toolJson = JsonMapper.builder().build()

internal fun <T> DomainResult<T>.toolResult(): CallToolResult {
    val payload = when (this) {
        is DomainResult.Success -> value
        is DomainResult.Failure -> ErrorResponse(error)
    }
    return CallToolResult.builder()
        .isError(this is DomainResult.Failure)
        .addTextContent(toolJson.writeValueAsString(payload))
        .build()
}

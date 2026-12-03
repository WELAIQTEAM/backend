package fitai.backend.adapters.`in`.mcp.progress

import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.fold

internal fun <T> DomainResult<T>.mcpResult(): T = fold(
    onSuccess = { it },
    onFailure = { throw IllegalArgumentException("${it.code}: ${it.message}") },
)

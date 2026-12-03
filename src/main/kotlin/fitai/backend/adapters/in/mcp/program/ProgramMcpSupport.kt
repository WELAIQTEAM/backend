package fitai.backend.adapters.`in`.mcp.program

import fitai.backend.shared.domain.DomainError

internal fun failure(error: DomainError): Nothing =
    throw IllegalArgumentException("${error.code}: ${error.message} ${error.metadata}".trim())

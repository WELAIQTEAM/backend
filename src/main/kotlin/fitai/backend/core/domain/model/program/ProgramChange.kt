package fitai.backend.core.domain.model.program

import java.time.Instant

data class ProgramChange(val createdAt: Instant, val provider: String, val prompt: String, val summary: String)

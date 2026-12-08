package fitai.backend.core.ports.template

import fitai.backend.core.domain.model.template.*
import java.util.UUID

interface TemplateRepository {
    fun find(userId: String, id: UUID): WorkoutTemplate?
    fun list(programId: UUID): List<WorkoutTemplate>
    fun save(template: WorkoutTemplate)
    fun resolve(template: WorkoutTemplate): WorkoutTemplate
}

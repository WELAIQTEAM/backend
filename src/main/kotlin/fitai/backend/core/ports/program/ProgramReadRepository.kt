package fitai.backend.core.ports.program

import fitai.backend.core.domain.model.program.ProgramStatus
import fitai.backend.core.domain.model.program.TrainingProgram
import fitai.backend.core.domain.model.program.WorkoutCounts

data class ProgramWithCounts(val program: TrainingProgram, val counts: WorkoutCounts, val preview: String?)

interface ProgramReadRepository {
    fun list(userId: String, statuses: Set<ProgramStatus>, createdBy: String?): List<ProgramWithCounts>
}

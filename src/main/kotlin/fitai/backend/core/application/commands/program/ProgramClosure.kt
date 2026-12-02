package fitai.backend.core.application.commands.program

import fitai.backend.core.domain.model.program.TrainingProgram
import fitai.backend.core.domain.model.workout.WorkoutStatus
import fitai.backend.core.domain.model.workout.events.WorkoutStatusChanged
import fitai.backend.core.ports.program.ProgramRepository
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Service
import java.time.Instant

@Service
class ProgramClosure(
    private val programRepository: ProgramRepository,
    private val events: ApplicationEventPublisher,
) {
    fun saveAndSkip(closed: TrainingProgram, at: Instant) {
        programRepository.saveLifecycle(closed)
        for (id in programRepository.skipScheduled(closed.id, at)) {
            events.publishEvent(WorkoutStatusChanged(closed.userId, closed.id, id, WorkoutStatus.SCHEDULED, WorkoutStatus.SKIPPED, at))
        }
    }

    @EventListener
    fun onWorkoutStatusChanged(event: WorkoutStatusChanged) {
        // Skips are only produced by explicit closure, whose reason has already been saved.
        if (event.to != WorkoutStatus.FINISHED) return
        val program = requireNotNull(programRepository.find(event.userId, event.programId))
        closeIfComplete(program, event.occurredAt)
    }

    fun closeIfComplete(program: TrainingProgram, at: Instant) {
        if (program.activatedAt == null || program.closedAt != null) return
        val result = program.closeIfComplete(at, programRepository.counts(program.id))
        if (result != program) programRepository.saveLifecycle(result)
    }
}

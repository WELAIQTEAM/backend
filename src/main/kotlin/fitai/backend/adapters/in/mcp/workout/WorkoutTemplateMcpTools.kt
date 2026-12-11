package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.core.domain.model.program.ProgramSchedule

import fitai.backend.adapters.`in`.http.template.TemplateRequest
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.mcp.program.failure
import fitai.backend.core.application.commands.template.*
import fitai.backend.core.application.queries.template.*
import fitai.backend.core.domain.model.template.*
import fitai.backend.shared.domain.fold
import org.springframework.ai.mcp.annotation.McpTool
import org.springframework.ai.mcp.annotation.McpToolParam
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.util.UUID

@Component
class WorkoutTemplateMcpTools(
    private val createHandler: CreateWorkoutTemplateHandler,
    private val updateHandler: UpdateWorkoutTemplateHandler,
    private val scheduleHandler: SetProgramScheduleHandler,
    private val listHandler: ListWorkoutTemplatesQueryHandler,
    private val getHandler: GetWorkoutTemplateQueryHandler,
) {
    @McpTool(name = "create_workout_template", description = "Create a reusable workout template with exact targets. Set program schedule after adding templates.")
    fun create(
        @McpToolParam(description = "Program UUID") programId: UUID, 
        @McpToolParam(description = "Title and ordered exercises with exact set targets") body: TemplateRequest): WorkoutTemplate =
        createHandler.handle(CreateWorkoutTemplateCommand(currentMcpUserId(), programId, body.title, body.exercises)).fold({ it }, ::failure)

    @McpTool(name = "update_workout_template", description = "Update template defaults. Keep templateExerciseId for existing entries when reordering.")
    fun update(
        @McpToolParam(description = "Program UUID") programId: UUID, 
        @McpToolParam(description = "Template UUID") templateId: UUID, 
        @McpToolParam(description = "Title and ordered exercises with exact set targets") body: TemplateRequest): WorkoutTemplate =
        updateHandler.handle(UpdateWorkoutTemplateCommand(currentMcpUserId(), programId, templateId, body.title, body.exercises)).fold({ it }, ::failure)

    @McpTool(name = "get_workout_template", description = "Read template defaults for editing.")
    fun get(
        @McpToolParam(description = "Program UUID") programId: UUID, 
        @McpToolParam(description = "Template UUID") templateId: UUID): WorkoutTemplate =
        getHandler.handle(GetWorkoutTemplateQuery(currentMcpUserId(), programId, templateId)).fold({ it }, ::failure)

    @McpTool(name = "list_workout_templates", description = "Preview templates with suggested set values and calendar recommendation.")
    fun list(
        @McpToolParam(description = "Program UUID") programId: UUID, 
        @McpToolParam(description = "Calendar date for recommendation, defaults to today UTC", required = false) date: LocalDate?): TemplatePreview =
        listHandler.handle(ListWorkoutTemplatesQuery(currentMcpUserId(), programId, date)).fold({ it }, ::failure)

    @McpTool(name = "set_program_schedule", description = "Finish setup after creating all templates. Saves the schedule and activates the program for immediate training.")
    fun schedule(
        @McpToolParam(description = "Program UUID") programId: UUID, 
        @McpToolParam(description = "ISO weekdays, Monday is 1") weekdays: List<Int>, 
        @McpToolParam(description = "Template UUIDs in cycle order") templateIds: List<UUID>,
        @McpToolParam(description = "Set true to stage a draft for replace_program", required = false)
        prepareForReplacement: Boolean?,
    ): ProgramSchedule {
        val command = SetProgramScheduleCommand(
            userId = currentMcpUserId(), programId = programId, schedule = ProgramSchedule(weekdays, templateIds),
            activateWhenReady = prepareForReplacement != true,
        )
        return scheduleHandler.handle(command).fold({ it }, ::failure)
    }
}

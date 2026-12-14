package fitai.backend.adapters.`in`.mcp.workout

import fitai.backend.adapters.`in`.http.template.TemplateRequest
import fitai.backend.adapters.`in`.mcp.currentMcpUserId
import fitai.backend.adapters.`in`.mcp.program.CHANGE_INSTRUCTION
import fitai.backend.adapters.`in`.mcp.program.toolResult
import fitai.backend.core.application.commands.template.*
import fitai.backend.core.application.queries.template.*
import io.modelcontextprotocol.spec.McpSchema.CallToolResult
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
    @McpTool(name = "create_workout_template", description = "Create a reusable workout template with exact targets. Set program schedule after adding templates." + CHANGE_INSTRUCTION)
    fun create(
        @McpToolParam(description = "Program UUID") programId: UUID, 
        @McpToolParam(description = "Title and ordered exercises with exact set targets") body: TemplateRequest): CallToolResult =
        createHandler.handle(CreateWorkoutTemplateCommand(currentMcpUserId(), programId, body.title, body.exercises)).toolResult()

    @McpTool(name = "update_workout_template", description = "Update template defaults. Keep templateExerciseId for existing entries when reordering." + CHANGE_INSTRUCTION)
    fun update(
        @McpToolParam(description = "Program UUID") programId: UUID, 
        @McpToolParam(description = "Template UUID") templateId: UUID, 
        @McpToolParam(description = "Title and ordered exercises with exact set targets") body: TemplateRequest): CallToolResult =
        updateHandler.handle(UpdateWorkoutTemplateCommand(currentMcpUserId(), programId, templateId, body.title, body.exercises)).toolResult()

    @McpTool(name = "get_workout_template", description = "Read template defaults for editing.")
    fun get(
        @McpToolParam(description = "Program UUID") programId: UUID, 
        @McpToolParam(description = "Template UUID") templateId: UUID): CallToolResult =
        getHandler.handle(GetWorkoutTemplateQuery(currentMcpUserId(), programId, templateId)).toolResult()

    @McpTool(name = "list_workout_templates", description = "Preview templates with suggested set values and calendar recommendation.")
    fun list(
        @McpToolParam(description = "Program UUID") programId: UUID, 
        @McpToolParam(description = "Calendar date for recommendation, defaults to today UTC", required = false) date: LocalDate?): CallToolResult =
        listHandler.handle(ListWorkoutTemplatesQuery(currentMcpUserId(), programId, date)).toolResult()

    @McpTool(name = "set_program_schedule", description = "Finish setup after creating all templates. Saves the schedule and activates the program for immediate training." + CHANGE_INSTRUCTION)
    fun schedule(
        @McpToolParam(description = "Program UUID") programId: UUID, 
        @McpToolParam(description = "ISO weekdays, Monday is 1") weekdays: List<Int>, 
        @McpToolParam(description = "Template UUIDs in cycle order") templateIds: List<UUID>,
        @McpToolParam(description = "Optional: true saves the schedule without activation", required = false)
        prepareForReplacement: Boolean?,
    ): CallToolResult {
        val command = SetProgramScheduleCommand(
            userId = currentMcpUserId(), programId = programId, weekdays = weekdays, templateIds = templateIds,
            activateWhenReady = prepareForReplacement != true,
        )
        return scheduleHandler.handle(command).toolResult()
    }
}

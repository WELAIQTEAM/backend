package fitai.backend.adapters.out.postgres.workout

import fitai.backend.core.domain.model.exercise.MeasurementType
import fitai.backend.core.domain.workout.startedWorkout
import fitai.backend.core.application.commands.workout.*
import fitai.backend.core.domain.model.workout.PlannedExerciseDraft
import fitai.backend.core.domain.model.workout.PlannedSetDraft
import fitai.backend.core.domain.model.workout.SetOutcome
import fitai.backend.core.domain.model.workout.SetValues
import fitai.backend.core.domain.model.workout.Workout
import fitai.backend.core.ports.workout.WorkoutReadRepository
import fitai.backend.core.ports.workout.WorkoutRepository
import fitai.backend.shared.domain.DomainResult
import fitai.backend.shared.domain.getOrThrow
import jakarta.persistence.EntityManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "WORKOUT_INTEGRATION_DB_URL", matches = "jdbc:postgresql:.*")
@Transactional
class WorkoutJpaIntegrationTest {
    @Autowired lateinit var workouts: WorkoutRepository
    @Autowired lateinit var reads: WorkoutReadRepository
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var em: EntityManager
    @Autowired lateinit var commands: WorkoutCommandHandler
    @Autowired lateinit var createWorkout: CreateWorkoutCommandHandler
    @Autowired lateinit var rebuildProgress: fitai.backend.core.application.commands.progress.RebuildWorkoutProgressHandler
    @Autowired lateinit var outboxProcessor: fitai.backend.adapters.out.postgres.outbox.OutboxProcessor
    @Autowired lateinit var mvc: MockMvc

    @Test
    fun `replacement history isolates owners and selects the latest actual execution with performed sets`() {
        val exercise = UUID.randomUUID()
        val owner = UUID.randomUUID().toString()
        val other = UUID.randomUUID().toString()
        for (user in listOf(owner, other)) {
            jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", user)
        }
        jdbc.update("insert into exercise_categories(id, name) values (919127, 'Replacement history')")
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919127, 'Test', 'reps')", exercise)
        fun perform(user: String, day: Long, vararg reps: Int, finished: Boolean = true) {
            val start = Instant.EPOCH.plusSeconds(day * 86400)
            val workout = session(user, at = start)
            for (count in reps) {
                val execution = workout.selectExercise(exercise).getOrThrow()
                workout.recordSet(execution, SetValues(SetOutcome.PERFORMED, reps = count), MeasurementType.REPS).getOrThrow()
            }
            if (finished) workout.finishWithSkips(start.plusSeconds(60), false, emptyList(), emptyList()).getOrThrow()
            workouts.save(workout)
        }
        perform(owner, 1, 21)
        perform(owner, 2, 14, 8)
        perform(other, 3, 77)
        perform(owner, 4, 42, finished = false)
        assertEquals(8, workouts.lastPerformedSets(owner, exercise).single().reps)
        assertEquals(77, workouts.lastPerformedSets(other, exercise).single().reps)
    }

    @Test
    fun `direct program deletion cascades only through the selected program`() {
        jdbc.execute(requireNotNull(javaClass.getResource("/sql/program_delete_cascade.sql")).readText())
    }

    @Test
    fun `rebuild progress replaces both projections after a correction`() {
        val user = "progress-${UUID.randomUUID()}"
        val exercise = UUID.randomUUID()
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", user)
        jdbc.update("insert into exercise_categories(id, name) values (919095, 'Progress test')")
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919095, 'Test', 'reps_weight')", exercise)
        val start = Instant.parse("2025-01-01T10:00:00Z")
        val workout = session(user, at = start)
        val execution = workout.selectExercise(exercise).getOrThrow()
        val setId = workout.recordSet(execution,
            SetValues(SetOutcome.PERFORMED, reps = 8, weightKg = BigDecimal("50")), MeasurementType.REPS_WEIGHT).getOrThrow()
        workout.finishWithSkips(start.plusSeconds(60), false, emptyList(), emptyList()).getOrThrow()
        workouts.save(workout)
        val command = fitai.backend.core.application.commands.progress.RebuildWorkoutProgressCommand(user, workout.id)
        rebuildProgress.handle(command)
        rebuildProgress.handle(command)
        assertEquals(1, jdbc.queryForObject("select count(*) from progress_exercise_sets where workout_id = ?", Int::class.java, workout.id))
        assertEquals(0, BigDecimal("400").compareTo(jdbc.queryForObject(
            "select lifted_volume_kg from progress_exercise_workouts where workout_id = ?", BigDecimal::class.java, workout.id)))
        val corrected = workouts.findForUpdate(user, workout.id)!!
        corrected.updateSet(setId, SetValues(SetOutcome.PERFORMED, reps = 5, weightKg = BigDecimal("60")), MeasurementType.REPS_WEIGHT).getOrThrow()
        workouts.save(corrected)
        rebuildProgress.handle(command)
        assertEquals(1, jdbc.queryForObject("select count(*) from progress_exercise_sets where workout_id = ?", Int::class.java, workout.id))
        assertEquals(0, BigDecimal("60").compareTo(jdbc.queryForObject(
            "select metric_value from progress_exercise_sets where set_id = ?", BigDecimal::class.java, setId)))
        assertEquals(0, BigDecimal("300").compareTo(jdbc.queryForObject(
            "select lifted_volume_kg from progress_exercise_workouts where workout_id = ?", BigDecimal::class.java, workout.id)))
        mvc.perform(delete("/api/v1/workouts/${workout.id}").with(jwt().jwt { it.subject(user) })).andExpect(status().isNoContent)
        rebuildProgress.handle(command)
        assertEquals(0, jdbc.queryForObject("select count(*) from progress_exercise_sets where workout_id = ?", Int::class.java, workout.id))
        assertEquals(0, jdbc.queryForObject("select count(*) from progress_exercise_workouts where workout_id = ?", Int::class.java, workout.id))
    }

    private fun session(
        user: String, exercises: List<PlannedExerciseDraft> = emptyList(),
        grouped: Boolean = false, at: Instant = Instant.parse("2025-01-01T10:00:00Z"),
    ): Workout {
        val programId = program(user)
        val template = UUID.randomUUID()
        jdbc.update("insert into workout_templates(id,program_id,title,exercises) values (?,?,'Workout','[]')", template, programId)
        return startedWorkout(
            exercises, at, if (grouped) listOf(0..1) else emptyList(), user, programId, template,
        )
    }

    @Test
    fun `finishing a workout persists an outbox event and processing updates progress`() {
        val user = "progress-event-${UUID.randomUUID()}"
        val exercise = UUID.randomUUID()
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", user)
        jdbc.update("insert into exercise_categories(id, name) values (919099, 'Progress events')")
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919099, 'Test', 'reps')", exercise)
        val workoutId = startFromTemplate(user, program(user))
        val planned = commands.addExercise(AddWorkoutExerciseCommand(user, workoutId, exercise)).getOrThrow()
        commands.recordPlannedExerciseSet(RecordPlannedExerciseSetCommand(user, workoutId, planned, null, SetValues(SetOutcome.PERFORMED, reps = 10))).getOrThrow()
        commands.finish(FinishWorkoutCommand(user, workoutId, false, emptyList(), emptyList())).getOrThrow()
        val eventId = jdbc.queryForObject("select id from outbox_messages where payload ->> 'workout_id' = ?", UUID::class.java, workoutId.toString())!!
        outboxProcessor.process(eventId)
        assertEquals(1, jdbc.queryForObject("select count(*) from progress_exercise_sets where workout_id = ?", Int::class.java, workoutId))
        assertNotNull(jdbc.queryForObject("select processed_at from outbox_messages where id = ?", java.sql.Timestamp::class.java, eventId))
    }

    @Test
    fun `add exercise and record extra sets through HTTP`() {
        val user = "extra-exercise-${UUID.randomUUID()}"
        val exercise = UUID.randomUUID()
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", user)
        jdbc.update("insert into exercise_categories(id, name) values (919092, 'Extra exercise HTTP')")
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919092, 'Test', 'reps')", exercise)
        val workoutId = startFromTemplate(user, program(user))
        val added = mvc.perform(post("/api/v1/workouts/$workoutId/planned-exercises").with(jwt().jwt { it.subject(user) })
            .contentType(MediaType.APPLICATION_JSON).content("""{"exercise_id":"$exercise"}"""))
            .andExpect(status().isCreated).andReturn()
        val id = com.fasterxml.jackson.databind.ObjectMapper().readTree(added.response.contentAsString).get("id").asText()
        mvc.perform(put("/api/v1/workouts/$workoutId/planned-exercises/$id/rest").with(jwt().jwt { it.subject(user) })
            .contentType(MediaType.APPLICATION_JSON).content("""{"rest_seconds":45}"""))
            .andExpect(status().isOk).andExpect(jsonPath("$.plan[0].rest_seconds").value(45))
        val setPath = "/api/v1/workouts/$workoutId/planned-exercises/$id/sets"
        for (reps in listOf(8, 10)) {
            mvc.perform(post(setPath).with(jwt().jwt { it.subject(user) }).contentType(MediaType.APPLICATION_JSON)
                .content("""{"set":{"outcome":"performed","reps":$reps}}"""))
                .andExpect(status().isCreated)
        }
        em.flush()
        em.clear()
        val detail = reads.findById(user, workoutId)!!
        assertEquals(0, detail.plan.single().sets.size)
        assertEquals(UUID.fromString(id), detail.executions.single().plannedExerciseId)
        assertEquals(45, detail.plan.single().restSeconds)
        assertEquals(listOf(8, 10), detail.executions.single().sets.map { it.reps })
        assertEquals(listOf(null, null), detail.executions.single().sets.map { it.plannedSetId })
        mvc.perform(put("/api/v1/workouts/$workoutId/exercise-executions/${detail.executions.single().id}/rest")
            .with(jwt().jwt { it.subject(user) }).contentType(MediaType.APPLICATION_JSON).content("""{"rest_seconds":60}"""))
            .andExpect(status().isNotFound)
        mvc.perform(post("/api/v1/workouts/$workoutId/exercise-executions").with(jwt().jwt { it.subject(user) })
            .contentType(MediaType.APPLICATION_JSON).content("""{"actual_exercise_id":"$exercise"}"""))
            .andExpect(status().isNotFound)
    }

    @Test
    fun `rest survives creation and HTTP updates`() {
        val user = "rest-${UUID.randomUUID()}"
        val exercise = UUID.randomUUID()
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", user)
        jdbc.update("insert into exercise_categories(id, name) values (919093, 'Rest HTTP')")
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919093, 'Test', 'reps')", exercise)
        val template = createTemplate(user, "Rest", """[{"exercise_id":"$exercise","rest_seconds":90}]""")
        val result = mvc.perform(post("/api/v1/workouts").with(jwt().jwt { it.subject(user) })
            .contentType(MediaType.APPLICATION_JSON).content("""{"template_id":"$template"}"""))
            .andExpect(status().isCreated).andExpect(jsonPath("$.plan[0].rest_seconds").value(90)).andReturn()
        val mapper = com.fasterxml.jackson.databind.ObjectMapper()
        val body = mapper.readTree(result.response.contentAsString)
        val workoutId = body.get("id").asText()
        val plannedId = body.get("plan")[0].get("id").asText()
        em.flush()
        em.clear()
        val path = "/api/v1/workouts/$workoutId/planned-exercises/$plannedId/rest"
        fun change(json: String) = mvc.perform(put(path).with(jwt().jwt { it.subject(user) }).contentType(MediaType.APPLICATION_JSON).content(json))
        change("""{"rest_seconds":-1}""").andExpect(status().isUnprocessableContent)
        change("""{}""").andExpect(status().isUnprocessableContent)
        change("""{"rest_seconds":45}""").andExpect(status().isOk).andExpect(jsonPath("$.plan[0].rest_seconds").value(45))
        em.flush()
        em.clear()
        assertEquals(45, workouts.findForUpdate(user, UUID.fromString(workoutId))!!.plannedExercises.single().restSeconds)
    }

    @Test
    fun `replace exercise through HTTP preserves plan and rejects incompatible targets and logged sets`() {
        val userId = "replace-exercise-${UUID.randomUUID()}"
        val original = UUID.randomUUID()
        val replacement = UUID.randomUUID()
        val incompatible = UUID.randomUUID()
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", userId)
        jdbc.update("insert into exercise_categories(id, name) values (919094, 'Replace exercise HTTP')")
        for (id in listOf(original, replacement)) {
            jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919094, 'Test', 'reps')", id)
        }
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919094, 'Timed', 'duration')", incompatible)
        val workout = session(userId, listOf(PlannedExerciseDraft(original, MeasurementType.REPS, sets = listOf(PlannedSetDraft(reps = 10)), restSeconds = 90)))
        val planned = workout.plannedExercises.single()
        workouts.save(workout)
        em.flush()
        em.clear()
        val path = "/api/v1/workouts/${workout.id}/planned-exercises/${planned.id}"
        fun replace(id: UUID) = mvc.perform(put(path).with(jwt().jwt { it.subject(userId) }).contentType(MediaType.APPLICATION_JSON).content("""{"exercise_id":"$id"}"""))
        replace(incompatible).andExpect(status().isUnprocessableContent).andExpect(jsonPath("$.code").value("workout.target.measurement_type"))
        replace(replacement).andExpect(status().isOk)
        em.flush()
        em.clear()
        val loaded = workouts.findForUpdate(userId, workout.id)!!
        assertEquals(replacement, loaded.plannedExercises.single().exerciseId)
        assertEquals(90, loaded.plannedExercises.single().restSeconds)
        assertEquals(planned.sets.single().id, loaded.plannedExercises.single().sets.single().id)
        loaded.recordPlannedExerciseSet(planned.id, null, SetValues(SetOutcome.PERFORMED, planned.sets.single().id, reps = 10), MeasurementType.REPS).getOrThrow()
        workouts.save(loaded)
        em.flush()
        em.clear()
        replace(original).andExpect(status().isConflict).andExpect(jsonPath("$.code").value("workout.planned_exercise.has_sets"))
    }

    @Test
    fun `delete planned exercise through HTTP persists removal and rejects performed sets`() {
        val userId = "remove-exercise-${UUID.randomUUID()}"
        val exerciseId = UUID.randomUUID()
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", userId)
        jdbc.update("insert into exercise_categories(id, name) values (919095, 'Remove exercise HTTP')")
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919095, 'Test', 'reps')", exerciseId)
        val workout = session(userId, List(3) { PlannedExerciseDraft(exerciseId, MeasurementType.REPS, sets = listOf(PlannedSetDraft(reps = 10))) }, grouped = true)
        val ids = workout.plannedExercises.map { it.id }
        workout.selectExercise(exerciseId, ids[0]).getOrThrow()
        workout.recordPlannedExerciseSet(ids[2], null, SetValues(SetOutcome.PERFORMED, reps = 10), MeasurementType.REPS).getOrThrow()
        workouts.save(workout)
        em.flush()
        em.clear()
        val base = "/api/v1/workouts/${workout.id}/planned-exercises"
        mvc.perform(delete("$base/${ids[2]}").with(jwt().jwt { it.subject(userId) }))
            .andExpect(status().isConflict).andExpect(jsonPath("$.code").value("workout.planned_exercise.has_performed_sets"))
        mvc.perform(delete("$base/${ids[0]}").with(jwt().jwt { it.subject(userId) })).andExpect(status().isNoContent)
        em.flush()
        em.clear()
        val loaded = workouts.findForUpdate(userId, workout.id)!!
        assertEquals(ids.drop(1), loaded.plannedExercises.map { it.id })
        assertEquals(listOf(0, 1), loaded.plannedExercises.map { it.position })
        assertEquals(0, loaded.workoutPlan.supersets.size)
        assertEquals(ids[2], loaded.exerciseExecutions.single().plannedExerciseId)
        mvc.perform(delete("$base/${ids[0]}").with(jwt().jwt { it.subject(userId) })).andExpect(status().isNotFound)
    }

    @Test
    fun `reorder through HTTP persists positions and preserves superset and set ids`() {
        val userId = "reorder-${UUID.randomUUID()}"
        val exerciseId = UUID.randomUUID()
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", userId)
        jdbc.update("insert into exercise_categories(id, name) values (919098, 'Reorder HTTP')")
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919098, 'Test', 'reps')", exerciseId)
        val workout = session(userId, List(3) { PlannedExerciseDraft(exerciseId, MeasurementType.REPS, sets = listOf(PlannedSetDraft(reps = 10))) }, grouped = true)
        val ids = workout.plannedExercises.map { it.id }
        val setIds = workout.plannedExercises.associate { it.id to it.sets.single().id }
        val groupId = workout.workoutPlan.supersets.single().id
        val executionId = workout.selectExercise(exerciseId, ids[0], null).getOrThrow()
        workouts.save(workout)
        em.clear()
        val path = "/api/v1/workouts/${workout.id}/exercise-order"
        val invalid = """{"planned_exercise_ids":["${ids[0]}","${ids[2]}","${ids[1]}"]}"""
        mvc.perform(put(path).with(jwt().jwt { it.subject(userId) }).contentType(MediaType.APPLICATION_JSON).content(invalid))
            .andExpect(status().isUnprocessableContent)
            .andExpect(jsonPath("$.code").value("workout.exercise_order.superset"))
        val valid = """{"planned_exercise_ids":["${ids[2]}","${ids[1]}","${ids[0]}"]}"""
        mvc.perform(put(path).with(jwt().jwt { it.subject(userId) }).contentType(MediaType.APPLICATION_JSON).content(valid))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.plan[0].id").value(ids[2].toString()))
            .andExpect(jsonPath("$.plan[1].id").value(ids[1].toString()))
            .andExpect(jsonPath("$.plan[1].superset_id").value(groupId.toString()))
        em.flush()
        jdbc.execute("SET CONSTRAINTS uq_planned_exercise_position IMMEDIATE")
        em.clear()
        val loaded = workouts.findForUpdate(userId, workout.id)!!
        assertEquals(listOf(ids[2], ids[1], ids[0]), loaded.plannedExercises.map { it.id })
        assertEquals(setIds, loaded.plannedExercises.associate { it.id to it.sets.single().id })
        assertEquals(executionId, loaded.exerciseExecutions.single().id)
        assertEquals(groupId, loaded.workoutPlan.supersets.single().id)
        assertEquals(listOf(ids[1], ids[0]), loaded.workoutPlan.supersets.single().exercises.map { it.id })
    }

    @Test
    fun `add exercise and record a set by plan id via HTTP`() {
        val userId = "add-exercise-http-${UUID.randomUUID()}"
        val exerciseId = UUID.randomUUID()
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", userId)
        jdbc.update("insert into exercise_categories(id, name) values (919096, 'Add exercise HTTP')")
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919096, 'Test', 'reps')", exerciseId)
        val workout = session(userId)
        workouts.save(workout)
        val base = "/api/v1/workouts/${workout.id}"
        mvc.perform(post("$base/planned-exercises").with(jwt().jwt { it.subject(userId) })
            .contentType(MediaType.APPLICATION_JSON).content("""{"exercise_id":"$exerciseId"}"""))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.id").exists())
        em.clear()
        val planId = workouts.findForUpdate(userId, workout.id)!!.plannedExercises.single().id
        mvc.perform(post("$base/planned-exercises/$planId/sets").with(jwt().jwt { it.subject(userId) })
            .contentType(MediaType.APPLICATION_JSON).content("""{"set":{"outcome":"performed","reps":10}}"""))
            .andExpect(status().isCreated)
        em.clear()
        val loaded = workouts.findForUpdate(userId, workout.id)!!
        assertEquals(planId, loaded.exerciseExecutions.single().plannedExerciseId)
        assertEquals(10, loaded.exerciseExecutions.single().sets.single().actualValues!!.reps)
    }

    @Test
    fun `workout responses include full unique catalog exercises from plan and executions`() {
        val userId = "workout-details-${UUID.randomUUID()}"
        val plannedId = UUID.randomUUID()
        val replacementId = UUID.randomUUID()
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", userId)
        jdbc.update("insert into exercise_categories(id, name) values (919003, 'Details')")
        jdbc.update("insert into muscles(id, name) values (919003, 'Chest')")
        jdbc.update("insert into exercises(id, category_id, name, measurement_type, description, video_url) values (?, 919003, 'Press', 'reps', 'Full description', 'https://example.com/video')", plannedId)
        jdbc.update("insert into exercises(id, category_id, name, measurement_type) values (?, 919003, 'Replacement', 'reps')", replacementId)
        jdbc.update("insert into exercise_muscles(exercise_id, muscle_id, profile_kind, display_percentage) values (?, 919003, 'overview', 75)", plannedId)
        val workoutId = session(userId, List(2) { PlannedExerciseDraft(plannedId, MeasurementType.REPS) }).also(workouts::save).id
        fun checkPlanned(path: String, start: Boolean = false) {
            val request = if (start) post(path) else get(path)
            mvc.perform(request.with(jwt().jwt { it.subject(userId) }))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.exercises.length()").value(1))
                .andExpect(jsonPath("$.exercises[0].id").value(plannedId.toString()))
                .andExpect(jsonPath("$.exercises[0].description").value("Full description"))
                .andExpect(jsonPath("$.exercises[0].video_url").value("https://example.com/video"))
                .andExpect(jsonPath("$.exercises[0].muscles[0].muscle_id").value(919003))
        }
        checkPlanned("/api/v1/workouts/$workoutId")
        commands.recordPlannedExerciseSet(RecordPlannedExerciseSetCommand(userId, workoutId, reads.findById(userId, workoutId)!!.plan.first().id, replacementId, SetValues(SetOutcome.PERFORMED, reps = 10))).getOrThrow()
        val detail = mvc.perform(get("/api/v1/workouts/$workoutId").with(jwt().jwt { it.subject(userId) }))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.exercises.length()").value(2))
            .andExpect(jsonPath("$.exercises[1].id").value(replacementId.toString()))
            .andReturn().response.contentAsString
        val list = mvc.perform(get("/api/v1/workouts").with(jwt().jwt { it.subject(userId) }))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        val mapper = com.fasterxml.jackson.databind.ObjectMapper()
        assertEquals(mapper.readTree(detail), mapper.readTree(list).single())
    }

    @Test
    fun `controller inherits HTTP mappings and parameter annotations from API interface`() {
        val userId = "workout-http-${UUID.randomUUID()}"
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", userId)
        mvc.perform(post("/api/v1/workouts")
            .with(jwt().jwt { it.subject(userId) })
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"template_id":"${createTemplate(userId, "Strength")}"}"""))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.title").value("Strength"))
            .andExpect(jsonPath("$.exercises.length()").value(0))
        mvc.perform(get("/api/v1/workouts")
            .with(jwt().jwt { it.subject(userId) })
            .param("limit", "10"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].title").value("Strength"))
        mvc.perform(post("/api/v1/workouts")
            .with(jwt().jwt { it.subject(userId) })
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"program_id":"${program(userId)}","title":"Invalid","scheduled_date":"2025-99-99"}"""))
            .andExpect(status().isUnprocessableContent)
    }

    @Test
    fun `list filters statuses and orders sessions by start time before pagination for the owner`() {
        val userId = "workout-filter-${UUID.randomUUID()}"
        val otherUser = "workout-filter-${UUID.randomUUID()}"
        for (id in listOf(userId, otherUser)) {
            jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", id)
        }
        fun workout(owner: String, title: String, start: String, finished: String?) {
            jdbc.update("""insert into workouts(id,user_id,program_id,template_id,title,started_at,finished_at)
                select gen_random_uuid(), ?, program_id,id,title,?::timestamptz,?::timestamptz from workout_templates where id=?""",
                owner, start, finished, createTemplate(owner, title))
        }
        workout(userId, "Active", "2025-01-02T10:00:00Z", null)
        workout(userId, "Finished", "2025-01-04T10:00:00Z", "2025-01-04T11:00:00Z")
        workout(otherUser, "Other", "2025-01-05T10:00:00Z", null)
        fun request(vararg statuses: String) = get("/api/v1/workouts")
            .with(jwt().jwt { it.subject(userId) }).param("status", *statuses)

        mvc.perform(request("finished", "in_progress").param("sort", "startedAt:desc").param("limit", "1").param("offset", "1"))
            .andExpect(status().isOk).andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].title").value("Active"))
        mvc.perform(request("finished", "in_progress").param("sort", "startedAt:asc"))
            .andExpect(status().isOk).andExpect(jsonPath("$[0].title").value("Active"))
        mvc.perform(request("finished"))
            .andExpect(status().isOk).andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].title").value("Finished"))
        mvc.perform(get("/api/v1/workouts").with(jwt().jwt { it.subject(userId) }))
            .andExpect(status().isOk).andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].title").value("Finished"))
        mvc.perform(request("in_progress"))
            .andExpect(status().isOk).andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].title").value("Active"))
        mvc.perform(request("scheduled"))
            .andExpect(status().isUnprocessableContent)
        mvc.perform(request("finished").param("sort", "scheduledAt:desc"))
            .andExpect(status().isUnprocessableContent)
    }

    @Test
    fun `commands validate catalog ownership and persist completed workout`() {
        val userId = "workout-command-${UUID.randomUUID()}"
        val exerciseId = UUID.randomUUID()
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", userId)
        jdbc.update("insert into exercise_categories(id, name) values (?, 'Command verification')", 919_002)
        jdbc.update(
            "insert into exercises(id, category_id, name, measurement_type) values (?, ?, 'Press', 'reps_weight')",
            exerciseId, 919_002,
        )
        jdbc.update("insert into muscles(id, name) values (919002, 'Chest')")
        jdbc.update("insert into exercise_muscles(exercise_id, muscle_id, profile_kind, display_percentage) values (?, 919002, 'overview', 75)", exerciseId)
        val workoutId = session(userId, listOf(PlannedExerciseDraft(
            exerciseId, MeasurementType.REPS_WEIGHT,
            sets = listOf(PlannedSetDraft(reps = 8, targetWeightKg = BigDecimal("50"))),
        ))).also(workouts::save).id
        assertNull(workouts.findForUpdate("another-user", workoutId))
        val missingExercise = commands.addExercise(AddWorkoutExerciseCommand(userId, workoutId, UUID.randomUUID()))
        assertEquals("workout.exercise.not_found", (missingExercise as DomainResult.Failure).error.code)
        val plan = reads.findById(userId, workoutId)!!.plan.single()
        val setId = commands.recordPlannedExerciseSet(RecordPlannedExerciseSetCommand(
            userId, workoutId, plan.id, null,
            SetValues(SetOutcome.PERFORMED, plan.sets.single().id, reps = 8, weightKg = BigDecimal("50"),
                startedAt = Instant.ofEpochMilli(1000), finishedAt = Instant.ofEpochMilli(2000)),
        )).getOrThrow()
        commands.finish(FinishWorkoutCommand(userId, workoutId)).getOrThrow()
        assertEquals("finished", reads.findById(userId, workoutId)!!.summary.status)
        val savedSet = reads.findById(userId, workoutId)!!.executions.single().sets.single()
        val started = reads.findById(userId, workoutId)!!.summary.startedAt.toEpochMilli()
        mvc.perform(get("/api/v1/workout-history").with(jwt().jwt { it.subject(userId) })
            .param("started_from_ms", started.toString()).param("started_to_ms", (started + 1).toString()))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].id").value(workoutId.toString()))
            .andExpect(jsonPath("$[0].exercises[0].name").value("Press"))
            .andExpect(jsonPath("$[0].exercises[0].muscles[0].muscle_id").value(919002))
            .andExpect(jsonPath("$[0].exercises[0].muscles[0].profile_kind").value("overview"))
            .andExpect(jsonPath("$[0].exercises[0].muscles[0].display_percentage").value(75))
            .andExpect(jsonPath("$[0].exercises[0].sets[0].weight_kg").value(50))
            .andExpect(jsonPath("$[0].exercises[0].sets[0].reps").value(8))
        assertEquals(setId, savedSet.id)
        assertEquals(Instant.ofEpochMilli(1000), savedSet.startedAt)
        assertEquals(Instant.ofEpochMilli(2000), savedSet.finishedAt)
        val restoredSet = workouts.findForUpdate(userId, workoutId)!!.exerciseExecutions.single().sets.single()
        assertEquals(savedSet.startedAt, restoredSet.startedAt)
        assertEquals(savedSet.finishedAt, restoredSet.finishedAt)
    }

    @Test
    fun `history filters by start time and owner before paginating`() {
        val userId = "history-${UUID.randomUUID()}"
        val other = "history-${UUID.randomUUID()}"
        listOf(userId, other).forEach { jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", it) }
        fun workout(owner: String, title: String, start: String, finished: String?) {
            jdbc.update("""insert into workouts(id,user_id,program_id,template_id,title,started_at,finished_at)
                select gen_random_uuid(), ?, program_id,id,title,?::timestamptz,?::timestamptz from workout_templates where id=?""",
                owner, start, finished, createTemplate(owner, title))
        }
        workout(userId, "First", "2025-01-01T00:00:00Z", "2025-01-01T01:00:00Z")
        workout(userId, "Second", "2025-01-02T00:00:00Z", "2025-01-02T01:00:00Z")
        workout(userId, "End", "2025-01-03T00:00:00Z", "2025-01-03T01:00:00Z")
        workout(userId, "After", "2025-01-03T00:00:00.001Z", "2025-01-03T01:00:00Z")
        workout(userId, "Active", "2025-01-02T00:00:00Z", null)
        workout(other, "Other", "2025-01-02T00:00:00Z", "2025-01-02T01:00:00Z")
        fun request() = get("/api/v1/workout-history").with(jwt().jwt { it.subject(userId) })
            .param("started_from_ms", "1735689600000").param("started_to_ms", "1735862400000")
        mvc.perform(request()).andExpect(status().isOk).andExpect(jsonPath("$.length()").value(3))
            .andExpect(jsonPath("$[0].template_id").isNotEmpty).andExpect(jsonPath("$[0].title").value("End")).andExpect(jsonPath("$[2].title").value("First"))
        mvc.perform(request().param("limit", "1").param("offset", "1"))
            .andExpect(status().isOk).andExpect(jsonPath("$[0].title").value("Second"))
        mvc.perform(request().param("limit", "101")).andExpect(status().isUnprocessableContent)
        mvc.perform(request().param("offset", "-1")).andExpect(status().isUnprocessableContent)
        mvc.perform(get("/api/v1/workout-history").with(jwt().jwt { it.subject(userId) })
            .param("started_from_ms", "1735862400000").param("started_to_ms", "1735689600000"))
            .andExpect(status().isUnprocessableContent)
    }

    @Test
    fun `migrated schema persists and reloads the complete workout graph`() {
        val userId = "workout-test-${UUID.randomUUID()}"
        val exerciseId = UUID.randomUUID()
        jdbc.update(
            "insert into users(id, gender, weight_kg) values (?, 'male', 80)", userId,
        )
        jdbc.update("insert into exercise_categories(id, name) values (?, 'Verification')", 919_001)
        jdbc.update(
            "insert into exercises(id, category_id, name, measurement_type) values (?, ?, 'Press', 'reps_weight')",
            exerciseId, 919_001,
        )
        val workout = session(userId, listOf(PlannedExerciseDraft(
            exerciseId, MeasurementType.REPS_WEIGHT,
            sets = listOf(PlannedSetDraft(reps = 10, targetWeightKg = BigDecimal("60"))),
        )))
        workouts.save(workout)
        em.flush()
        em.clear()
        val planned = reads.findById(userId, workout.id)!!
        assertEquals(BigDecimal("60.00"), planned.plan.single().sets.single().targetWeightKg)
        val planId = planned.plan.single().id
        val targetId = planned.plan.single().sets.single().id
        val reloaded = workouts.findForUpdate(userId, workout.id)!!
        val start = Instant.parse("2025-01-01T10:00:00Z")
        val executionId = reloaded.selectExercise(exerciseId, planId).getOrThrow()
        reloaded.recordSet(
            executionId,
            SetValues(SetOutcome.PERFORMED, targetId, reps = 8, weightKg = BigDecimal("55")),
            MeasurementType.REPS_WEIGHT,
        ).getOrThrow()
        reloaded.finishWithSkips(start.plusSeconds(1800), false, emptyList(), emptyList()).getOrThrow()
        workouts.save(reloaded)
        em.flush()
        em.clear()
        val restored = workouts.findForUpdate(userId, workout.id)!!
        assertNotNull(restored.finishedAt)
        val recordedId = restored.exerciseExecutions.single().sets.single().id
        restored.updateSet(
            recordedId,
            SetValues(SetOutcome.PERFORMED, reps = 8, weightKg = BigDecimal("57")),
            MeasurementType.REPS_WEIGHT,
        ).getOrThrow()
        workouts.save(restored)
        em.flush()
        em.clear()
        assertEquals(
            BigDecimal("57.00"),
            workouts.findForUpdate(userId, workout.id)!!.exerciseExecutions.single().sets.single().actualValues?.weightKg,
        )
        assertEquals("finished", reads.findById(userId, workout.id)!!.summary.status)
        assertEquals(emptyList<UUID>(), reads.completionPreview(userId, workout.id)!!.exercises)
        assertEquals(1, reads.list(userId, listOf("finished"), limit = 50, offset = 0).size)
        assertNull(reads.findById("another-user", workout.id))
        val removable = session(userId, listOf(PlannedExerciseDraft(
            exerciseId, MeasurementType.REPS_WEIGHT,
            sets = listOf(PlannedSetDraft(reps = 1, targetWeightKg = BigDecimal.ONE)),
        )))
        workouts.save(removable)
        em.flush()
        em.clear()
        workouts.delete(workouts.findForUpdate(userId, removable.id)!!)
        em.flush()
        em.clear()
        assertNull(reads.findById(userId, removable.id))
    }

    @Test
    @Transactional
    fun `migration groups historical workouts into anchored occupied windows per owner`() {
        // Isolated schema and transactional DDL keep the database shared by other tests intact.
        val schema = "migration_" + UUID.randomUUID().toString().replace("-", "")
        jdbc.execute("create schema $schema")
        jdbc.execute("set local search_path to $schema")
        fun migrate(filename: String) {
            val script = requireNotNull(javaClass.getResource("/db/migration/$filename")).readText()
            jdbc.execute(script)
        }
        migrate("V1__create_users.sql")
        migrate("V2__create_exercise_catalog.sql")
        migrate("V3__create_workouts.sql")
        jdbc.update("insert into users(id,gender,weight_kg) values ('a','male',80),('b','female',60)")
        jdbc.execute("""
            insert into workouts(id,user_id,title,scheduled_date,started_at,finished_at) values
            (gen_random_uuid(),'a','UTC anchor',null,'2026-01-06 01:00+03','2026-01-06 02:00+03'),
            (gen_random_uuid(),'a','Day 84','2026-03-29','2026-03-30 10:00Z','2026-03-30 11:00Z'),
            (gen_random_uuid(),'a','Day 85','2026-03-30',null,null),
            (gen_random_uuid(),'a','After gap','2026-09-14',null,null),
            (gen_random_uuid(),'b','Different anchor','2026-03-28',null,null)
        """)
        migrate("V11__training_programs.sql")
        assertEquals(4, jdbc.queryForObject("select count(*) from training_programs where title='Program'", Int::class.java))
        assertEquals(12, jdbc.queryForObject("select count(*) from training_program_phases where duration_weeks=4", Int::class.java))
        assertEquals(listOf("Adaptation", "Build", "Peak"), jdbc.queryForList("""
            select f.title from training_program_phases f join training_programs p on p.id=f.program_id
            where p.user_id='b' order by f.position
        """, String::class.java))
        assertEquals(listOf("2026-01-05","2026-03-30","2026-09-14"), jdbc.queryForList(
            "select start_date::text from training_programs where user_id='a' order by start_date", String::class.java))
        assertEquals(2, jdbc.queryForObject("""
            select count(*) from workouts w join training_programs p on w.program_id=p.id
            where p.closure_reason='all_workouts_terminal' and p.closed_at='2026-03-30 11:00Z'
        """, Int::class.java))
    }

    private fun createTemplate(user: String, title: String, exercises: String = "[]"): UUID {
        val response = mvc.perform(post("/api/v1/programs/${program(user)}/workout-templates")
            .with(jwt().jwt { it.subject(user) }).contentType(MediaType.APPLICATION_JSON)
            .content("""{"title":"$title","exercises":$exercises}"""))
            .andExpect(status().isCreated).andReturn()
        return UUID.fromString(com.fasterxml.jackson.databind.ObjectMapper().readTree(response.response.contentAsString)["id"].asText())
    }

    private fun startFromTemplate(user: String, programId: UUID): UUID {
        val id = UUID.randomUUID()
        jdbc.update("insert into workout_templates(id,program_id,title,exercises) values (?,?,'Workout','[]')", id, programId)
        return createWorkout.create(CreateWorkoutCommand(user, id)).getOrThrow()
    }

    private fun program(userId: String): UUID {
        val id = UUID.randomUUID()
        jdbc.update("""
            insert into training_programs(id,user_id,title,start_date,duration_weeks,activated_at)
            values (?,?,'Test program','2020-01-01',2000,now())
        """, id, userId)
        jdbc.update("insert into training_program_phases values (?,0,'Training',2000)", id)
        return id
    }
    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun datasource(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { System.getenv("WORKOUT_INTEGRATION_DB_URL") }
        }
    }
}

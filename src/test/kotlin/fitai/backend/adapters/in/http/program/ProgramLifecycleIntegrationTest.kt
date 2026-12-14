package fitai.backend.adapters.`in`.http.program

import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import tools.jackson.databind.ObjectMapper
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "WORKOUT_INTEGRATION_DB_URL", matches = "jdbc:postgresql:.*")
class ProgramLifecycleIntegrationTest {
    @Autowired lateinit var mvc: MockMvc
    @Autowired lateinit var jdbc: JdbcTemplate
    @Autowired lateinit var json: ObjectMapper
    private val user = "program-test-${UUID.randomUUID()}"
    private val today = LocalDate.now(ZoneOffset.UTC)

    @BeforeEach
    fun createOwner() {
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", user)
    }

    private fun request(builder: MockHttpServletRequestBuilder, payload: String? = null) =
        mvc.perform(builder.with(jwt().jwt { it.subject(user) }).apply {
            if (payload != null) contentType("application/json").content(payload)
        })

    private fun draft(): String {
        val response = request(post("/api/v1/programs"),
            """{"title":"Strength","duration_weeks":2,"phases":[{"title":"Build","duration_weeks":2}]}""")
            .andExpect(status().isCreated).andReturn()
        return json.readTree(response.response.contentAsString)["id"].asText()
    }

    private fun schedule(program: String): String {
        val response = request(post("/api/v1/programs/$program/workout-templates"), """{"title":"Session"}""")
            .andExpect(status().isCreated).andReturn()
        val id = json.readTree(response.response.contentAsString)["id"].asText()
        request(put("/api/v1/programs/$program/schedule"), """{"weekdays":[1,3,5],"template_ids":["$id"]}""")
            .andExpect(status().isOk)
        return id
    }

    private fun start(template: String): String {
        val response = request(post("/api/v1/workouts"), """{"template_id":"$template"}""")
            .andExpect(status().isCreated).andExpect(jsonPath("$.template_id").value(template)).andReturn()
        return json.readTree(response.response.contentAsString)["id"].asText()
    }

    @Test
    fun `switching programs preserves history and supports retries and switching back`() {
        val first = draft()
        val firstTemplate = schedule(first)
        request(post("/api/v1/programs/$first/activate")).andExpect(status().isOk)
        val workout = start(firstTemplate)
        val second = draft()
        val secondTemplate = schedule(second)
        fun switch(from: String, to: String, key: String) =
            request(post("/api/v1/programs/$from/replace").header("Idempotency-Key", key),
                """{"replacement_program_id":"$to"}""")

        switch(first, second, "switch-1").andExpect(status().isConflict)
            .andExpect(jsonPath("$.meta.workoutId").value(workout))
        request(post("/api/v1/workouts/$workout/finish"), "{}").andExpect(status().isOk)
        repeat(2) { switch(first, second, "switch-1").andExpect(status().isOk) }
        request(get("/api/v1/programs/$first")).andExpect(jsonPath("$.status").value("draft"))
            .andExpect(jsonPath("$.counts.finished").value(1)).andExpect(jsonPath("$.start_date").doesNotExist())
        val nextWorkout = start(secondTemplate)
        request(post("/api/v1/workouts/$nextWorkout/finish"), "{}").andExpect(status().isOk)
        switch(second, first, "switch-1").andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("program.key.conflict"))
        switch(second, first, "switch-2").andExpect(status().isOk)
        switch(first, second, "switch-3").andExpect(status().isOk)
        request(get("/api/v1/programs/$second")).andExpect(jsonPath("$.status").value("active"))
    }

    @Test
    fun `list filters programs by their activation state`() {
        val draftId = draft()
        val activeId = draft()
        schedule(activeId)
        request(post("/api/v1/programs/$activeId/activate")).andExpect(status().isOk)
        for ((state, id) in mapOf("draft" to draftId, "active" to activeId)) {
            request(get("/api/v1/programs").param("status", state))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].status").value(state))
        }
    }

    @Test
    fun `start requires activation and finishing leaves the program active`() {
        val id = draft()
        request(post("/api/v1/programs/$id/activate")).andExpect(status().isConflict)
        val template = schedule(id)
        request(post("/api/v1/workouts"), """{"template_id":"$template"}""").andExpect(status().isConflict)
        request(post("/api/v1/programs/$id/activate")).andExpect(status().isOk)
        val session = start(template)
        request(post("/api/v1/workouts"), """{"template_id":"$template"}""").andExpect(status().isConflict)
            .andExpect(jsonPath("$.meta.workoutId").value(session))
        val programPath = "/api/v1/programs/$id"
        request(get(programPath)).andExpect(jsonPath("$.start_date").doesNotExist())
            .andExpect(jsonPath("$.current_week").doesNotExist())
        request(post("/api/v1/workouts/$session/finish"), "{}").andExpect(status().isOk)
        request(get(programPath)).andExpect(jsonPath("$.start_date").value(today.toString()))
            .andExpect(jsonPath("$.current_week").value(1)).andExpect(jsonPath("$.current_phase").value(1))
        jdbc.update("update training_programs set start_date=? where id=?", today.minusWeeks(1), UUID.fromString(id))
        val second = start(template)
        request(post("/api/v1/workouts/$second/finish"), "{}").andExpect(status().isOk)
        request(get(programPath)).andExpect(jsonPath("$.start_date").value(today.minusWeeks(1).toString()))
            .andExpect(jsonPath("$.current_week").value(2))
        jdbc.update("update training_programs set start_date=? where id=?", today.minusWeeks(2), UUID.fromString(id))
        request(get("/api/v1/programs/$id")).andExpect(jsonPath("$.status").value("active"))
        start(template)
    }

    @Test
    fun `active program allows a workout before its start date`() {
        val id = draft()
        val template = schedule(id)
        request(post("/api/v1/programs/$id/activate")).andExpect(status().isOk)
        jdbc.update("update training_programs set start_date=? where id=?", today.plusWeeks(1), UUID.fromString(id))

        start(template)
    }

    @Test
    fun `MCP creates a draft schedules a workout and activates it`() {
        fun call(name: String, arguments: String, expectedError: Boolean = false): tools.jackson.databind.JsonNode {
            val payload = """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$name","arguments":$arguments}}"""
            val response = request(post("/mcp").header("Accept", "application/json, text/event-stream"), payload)
                .andExpect(status().isOk).andReturn().response.contentAsString
            val data = response.lineSequence().firstOrNull { it.startsWith("data:") }?.removePrefix("data:") ?: response
            val reply = json.readTree(data)
            org.junit.jupiter.api.Assertions.assertFalse(reply.has("error"), data)
            val result = reply["result"]
            org.junit.jupiter.api.Assertions.assertEquals(expectedError, result.path("isError").asBoolean(false), data)
            return json.readTree(result["content"][0]["text"].asText())
        }
        val program = call("create_program", """{"body":{"title":"MCP program","durationWeeks":1}}""")
        val id = program["id"].asText()
        val template = call("create_workout_template", """{"programId":"$id","body":{"title":"Session"}}""")["id"].asText()
        call("set_program_schedule", """{"programId":"$id","weekdays":[1],"templateIds":["$template"]}""")
        val activated = call("get_program", """{"programId":"$id"}""")
        org.junit.jupiter.api.Assertions.assertEquals("active", activated["status"].asText())
        val session = start(template)
        request(post("/api/v1/workouts/$session/finish"), "{}").andExpect(status().isOk)

        val next = draft()
        val nextTemplate = call("create_workout_template", """{"programId":"$next","body":{"title":"Next session"}}""")["id"].asText()
        call("set_program_schedule", """{"programId":"$next","weekdays":[1],"templateIds":["$nextTemplate"]}""")
        request(get("/api/v1/programs").param("status", "active")).andExpect(jsonPath("$.length()").value(2))
        call("replace_program", """{"programId":"$id","body":{"replacementProgramId":"$next"},"key":"mcp-switch"}""")
        val stale = call("set_program_schedule", """{"programId":"$id","weekdays":[1],"templateIds":["$template"]}""", expectedError = true)
        org.junit.jupiter.api.Assertions.assertEquals("program.state.conflict", stale["code"].asString())
        org.junit.jupiter.api.Assertions.assertTrue(stale["detail"].asString().isNotBlank())
        org.junit.jupiter.api.Assertions.assertTrue(stale["meta"].isObject)
        jdbc.update("update training_programs set start_date=? where id=?", today.plusWeeks(1), UUID.fromString(next))
        val started = call("start_workout", """{"templateId":"$nextTemplate"}""")
        org.junit.jupiter.api.Assertions.assertTrue(started["id"].asString().isNotBlank())
    }

    @Test
    fun `preview and start use the last performed set or the corresponding template default`() {
        val program = draft()
        val exercise = UUID.randomUUID()
        jdbc.update("insert into exercise_categories(id,name) values (919110,'Template tests') on conflict do nothing")
        jdbc.update("insert into exercises(id,category_id,name,measurement_type) values (?,919110,'Press','reps_weight')", exercise)
        val path = "/api/v1/programs/$program/workout-templates"
        val body = """{"title":"Upper","exercises":[{"exercise_id":"$exercise","sets":[
            {"reps":8,"weight_kg":40},{"reps":6,"weight_kg":35}]}]}"""
        val template = json.readTree(request(post(path), body).andExpect(status().isCreated)
            .andReturn().response.contentAsString)["id"].asText()
        request(put("/api/v1/programs/$program/schedule"), """{"weekdays":[1],"template_ids":["$template"]}""")
            .andExpect(status().isOk)
        request(post("/api/v1/programs/$program/activate")).andExpect(status().isOk)
        val first = start(template)
        val row = json.readTree(request(get("/api/v1/workouts/$first")).andReturn().response.contentAsString)["plan"][0]
        val exerciseEntry = row["id"].asText()
        val firstSet = row["sets"][0]["id"].asText()
        val skipped = row["sets"][1]["id"].asText()
        request(post("/api/v1/workouts/$first/planned-exercises/$exerciseEntry/sets"),
            """{"set":{"planned_set_id":"$firstSet","outcome":"performed","reps":10,"weight_kg":45}}""").andExpect(status().isCreated)
        request(post("/api/v1/workouts/$first/finish"), """{"confirm_skips":true,"skip_planned_set_ids":["$skipped"]}""")
            .andExpect(status().isOk)
        request(get(path)).andExpect(status().isOk)
            .andExpect(jsonPath("$.templates[0].exercises[0].sets[0].weight_kg").value(45))
            .andExpect(jsonPath("$.templates[0].exercises[0].sets[0].reps").value(10))
            .andExpect(jsonPath("$.templates[0].exercises[0].sets[1].weight_kg").value(35))
        request(get("$path/$template")).andExpect(jsonPath("$.exercises[0].sets[0].weight_kg").value(40))
        val second = start(template)
        request(get("/api/v1/workouts/$second"))
            .andExpect(jsonPath("$.plan[0].sets[0].reps").value(10))
            .andExpect(jsonPath("$.plan[0].sets[0].target_weight_kg").value(45))
            .andExpect(jsonPath("$.plan[0].sets[1].target_weight_kg").value(35))
    }

    @Test
    fun `preview start and PUT use actual replacement history and persist only opted in rows`() {
        val program = draft()
        val template = schedule(program)
        val original = UUID.randomUUID()
        val replacement = UUID.randomUUID()
        val unused = UUID.randomUUID()
        val timed = UUID.randomUUID()
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        val path = "/api/v1/programs/$program/workout-templates/$template"
        val workouts = "/api/v1/workouts"
        jdbc.update("insert into exercise_categories(id,name) values (951734,'Replacement') on conflict do nothing")
        for (id in listOf(original, replacement, unused, timed)) {
            jdbc.update("insert into exercises(id,category_id,name,measurement_type) values (?,951734,?,?)",
                id, id.toString(), if (id == timed) "duration" else "reps_weight")
        }
        fun row(id: UUID, count: Int): String {
            val sets = List(count) { """{"reps":12,"weight_kg":80}""" }.joinToString()
            return """{"template_exercise_id":"$id","exercise_id":"$original","rest_seconds":42,"sets":[$sets]}"""
        }
        val defaults = """{"title":"Session","exercises":[${row(first, 2)},${row(second, 4)}]}"""
        request(put(path), defaults).andExpect(status().isOk)
        request(post("/api/v1/programs/$program/activate")).andExpect(status().isOk)
        val history = start(template)
        val old = json.readTree(request(get("$workouts/$history")).andReturn().response.contentAsString)["plan"]
        val entry = old[1]["id"].asString()
        val other = "other-${UUID.randomUUID()}"
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", other)
        mvc.perform(post("$workouts/replacement-preview").with(jwt().jwt { it.subject(other) })
            .contentType("application/json")
            .content("""{"template_id":"$template","template_exercise_id":"$first","exercise_id":"$replacement"}"""))
            .andExpect(status().isNotFound).andExpect(jsonPath("$.code").value("template.not_found"))
        mvc.perform(put("$workouts/$history/planned-exercises/$entry").with(jwt().jwt { it.subject(other) })
            .contentType("application/json").content("""{"exercise_id":"$replacement","use_in_future_workouts":true}"""))
            .andExpect(status().isNotFound).andExpect(jsonPath("$.code").value("workout.not_found"))
        for (index in listOf(0, 2, 3)) {
            val set = old[1]["sets"][index]["id"].asString()
            request(post("$workouts/$history/planned-exercises/$entry/sets"),
                """{"actual_exercise_id":"$replacement","set":{"planned_set_id":"$set","outcome":"performed",
                    "reps":${10 - index},"weight_kg":${20 + index}}}""").andExpect(status().isCreated)
        }
        request(put("$workouts/$history/planned-exercises/$entry"),
            """{"exercise_id":"$unused","use_in_future_workouts":true}""")
            .andExpect(status().isConflict).andExpect(jsonPath("$.code").value("workout.planned_exercise.has_sets"))
        request(post("$workouts/$history/finish"),
            """{"confirm_skips":true,"skip_planned_exercise_ids":["${old[0]["id"].asString()}"],
                "skip_planned_set_ids":["${old[1]["sets"][1]["id"].asString()}"]}""").andExpect(status().isOk)
        fun preview(id: UUID, exercise: UUID) = request(post("$workouts/replacement-preview"),
            """{"template_id":"$template","template_exercise_id":"$id","exercise_id":"$exercise"}""")
        preview(second, replacement).andExpect(status().isOk)
            .andExpect(jsonPath("$.sets[*].reps").value(org.hamcrest.Matchers.contains(10, 8, 7, 7)))
            .andExpect(jsonPath("$.sets[3].weight_kg").value(23))
            .andExpect(jsonPath("$.rest_seconds").value(42))
        preview(first, replacement).andExpect(jsonPath("$.sets[*].reps").value(org.hamcrest.Matchers.contains(10, 8)))
        preview(first, unused).andExpect(jsonPath("$.sets[*].reps").value(org.hamcrest.Matchers.contains(0, 0)))
            .andExpect(jsonPath("$.sets[0].weight_kg").value(0))
        preview(first, timed).andExpect(status().isUnprocessableContent)
            .andExpect(jsonPath("$.code").value("workout.target.measurement_type"))
        preview(UUID.randomUUID(), unused).andExpect(status().isUnprocessableContent)
        request(get(path)).andExpect(jsonPath("$.exercises[1].exercise_id").value(original.toString()))
        val key = UUID.randomUUID()
        fun submit(payload: String) = request(post(workouts).header("Idempotency-Key", key), payload)
        val body = """{"template_id":"$template","exercise_order":["$second","$first"],"replacements":[
            {"template_exercise_id":"$second","exercise_id":"$replacement","use_in_future_workouts":true},
            {"template_exercise_id":"$first","exercise_id":"$unused"}]}"""
        for (invalid in listOf("1", "null", "\"true\"")) {
            submit(body.replace("true", invalid)).andExpect(status().isUnprocessableContent)
                .andExpect(jsonPath("$.code").value("workout.request.invalid"))
        }
        submit(body.replace(unused.toString(), timed.toString())).andExpect(status().isUnprocessableContent)
        request(get(path)).andExpect(jsonPath("$.exercises[1].exercise_id").value(original.toString()))
        val created = submit(body).andExpect(status().isCreated)
            .andExpect(jsonPath("$.plan[0].sets[*].reps").value(org.hamcrest.Matchers.contains(10, 8, 7, 7)))
            .andExpect(jsonPath("$.plan[0].sets[3].target_weight_kg").value(23))
            .andExpect(jsonPath("$.plan[1].sets[0].target_weight_kg").value(0))
            .andExpect(jsonPath("$.executions").isEmpty()).andReturn().response
        val current = json.readTree(created.contentAsString)
        val id = current["id"].asString()
        submit(body.replace("true", "false")).andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("workout.start.key.conflict"))
        request(get(path)).andExpect(jsonPath("$.exercises[0].exercise_id").value(original.toString()))
            .andExpect(jsonPath("$.exercises[1].exercise_id").value(replacement.toString()))
        val planned = current["plan"][1]["id"].asString()
        val url = "$workouts/$id/planned-exercises/$planned"
        request(put(url), """{"exercise_id":"$replacement"}""").andExpect(status().isOk)
            .andExpect(jsonPath("$.plan[1].id").value(planned))
            .andExpect(jsonPath("$.plan[1].sets[0].id").value(current["plan"][1]["sets"][0]["id"].asString()))
            .andExpect(jsonPath("$.plan[1].sets[*].reps").value(org.hamcrest.Matchers.contains(10, 8)))
        request(get(path)).andExpect(jsonPath("$.exercises[0].exercise_id").value(original.toString()))
        request(put(url), """{"exercise_id":"$unused","use_in_future_workouts":true}""")
            .andExpect(status().isOk).andExpect(jsonPath("$.executions").isEmpty())
        request(get(path)).andExpect(jsonPath("$.exercises[0].exercise_id").value(unused.toString()))
            .andExpect(jsonPath("$.exercises[0].sets[0].weight_kg").value(0))
            .andExpect(jsonPath("$.exercises[0].sets[0].reps").value(0))
        request(post("$workouts/$id/finish"), """{"confirm_skips":true,
            "skip_planned_exercise_ids":["$planned","${current["plan"][0]["id"].asString()}"]}""").andExpect(status().isOk)
        val next = start(template)
        request(get("$workouts/$next")).andExpect(jsonPath("$.plan[0].exercise_id").value(unused.toString()))
            .andExpect(jsonPath("$.plan[0].sets[*].reps").value(org.hamcrest.Matchers.contains(0, 0)))
            .andExpect(jsonPath("$.plan[1].exercise_id").value(replacement.toString()))
            .andExpect(jsonPath("$.plan[1].sets[*].reps").value(org.hamcrest.Matchers.contains(10, 8, 7, 7)))
        request(get("$workouts/$history")).andExpect(jsonPath("$.plan[1].exercise_id").value(original.toString()))
            .andExpect(jsonPath("$.plan[1].sets[0].reps").value(12))
        val nextRow = json.readTree(request(get("$workouts/$next")).andReturn().response.contentAsString)["plan"][0]
        request(put(path), """{"title":"Edited","exercises":[${row(second, 4)}]}""").andExpect(status().isOk)
        request(put("$workouts/$next/planned-exercises/${nextRow["id"].asString()}"),
            """{"exercise_id":"$replacement","use_in_future_workouts":true}""")
            .andExpect(status().isNotFound).andExpect(jsonPath("$.code").value("template.not_found"))
        request(get("$workouts/$next")).andExpect(jsonPath("$.plan[0].exercise_id").value(unused.toString()))
        request(put("$workouts/$next/planned-exercises/${nextRow["id"].asString()}"),
            """{"exercise_id":"$replacement","use_in_future_workouts":false}""")
            .andExpect(status().isOk).andExpect(jsonPath("$.plan[0].sets[0].reps").value(10))
        request(get(path)).andExpect(jsonPath("$.exercises.length()").value(1))
            .andExpect(jsonPath("$.exercises[0].exercise_id").value(original.toString()))
    }

    @Test
    fun `customized start is atomic and replay returns the same workout after completion`() {
        val program = draft()
        val template = schedule(program)
        val original = UUID.randomUUID()
        val replacement = UUID.randomUUID()
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        jdbc.update("insert into exercise_categories(id,name) values (919111,'Start edits') on conflict do nothing")
        for (exercise in listOf(original, replacement)) {
            jdbc.update("insert into exercises(id,category_id,name,measurement_type) values (?,919111,?,'reps_weight')",
                exercise, exercise.toString())
        }
        val templatePath = "/api/v1/programs/$program/workout-templates/$template"
        request(put(templatePath), """{"title":"Session","exercises":[
            {"template_exercise_id":"$first","exercise_id":"$original","rest_seconds":25},
            {"template_exercise_id":"$second","exercise_id":"$original","rest_seconds":50}]}""").andExpect(status().isOk)
        request(post("/api/v1/programs/$program/activate")).andExpect(status().isOk)
        val key = UUID.randomUUID()
        fun submit(payload: String) = request(post("/api/v1/workouts").header("Idempotency-Key", key), payload)
        val body = """{"template_id":"$template","exercise_order":["$second","$first"],
            "replacements":[{"template_exercise_id":"$second","exercise_id":"$replacement"}]}"""
        submit(body.replace(first.toString(), second.toString())).andExpect(status().isUnprocessableContent)
            .andExpect(jsonPath("$.code").value("workout.exercise_order.invalid"))
        submit("""{"template_id":"$template","replacements":[null]}""").andExpect(status().isUnprocessableContent)
        submit("""{"template_id":"$template","replacements":[
            {"template_exercise_id":"${UUID.randomUUID()}","exercise_id":"$replacement"}]}""")
            .andExpect(status().isUnprocessableContent)
            .andExpect(jsonPath("$.code").value("workout.start.replacements.invalid"))
        val response = submit(body).andExpect(status().isCreated)
            .andExpect(jsonPath("$.plan[0].exercise_id").value(replacement.toString()))
            .andExpect(jsonPath("$.plan[0].rest_seconds").value(50))
            .andExpect(jsonPath("$.plan[1].exercise_id").value(original.toString()))
            .andReturn().response
        val workout = json.readTree(response.contentAsString)["id"].asText()
        submit(body).andExpect(status().isCreated).andExpect(jsonPath("$.id").value(workout))
        submit("""{"template_id":"$template"}""").andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("workout.start.key.conflict"))
        request(get(templatePath)).andExpect(jsonPath("$.exercises[0].template_exercise_id").value(first.toString()))
            .andExpect(jsonPath("$.exercises[1].exercise_id").value(original.toString()))
        // Complete both exercises as skips using the IDs of the generated workout plan.
        val plan = json.readTree(response.contentAsString)["plan"]
        val skips = (0 until plan.size()).map { index -> plan[index]["id"].asString() }
        request(post("/api/v1/workouts/$workout/finish"),
            """{"confirm_skips":true,"skip_planned_exercise_ids":${json.writeValueAsString(skips)}}""")
            .andExpect(status().isOk)
        submit(body).andExpect(status().isCreated).andExpect(jsonPath("$.id").value(workout))
            .andExpect(jsonPath("$.status").value("finished"))
    }

    @Test
    fun `start dissolves only requested template supersets before applying exercise order`() {
        val program = draft()
        val template = schedule(program)
        val exercise = UUID.randomUUID()
        jdbc.update("insert into exercise_categories(id,name) values (919111,'Start edits') on conflict do nothing")
        jdbc.update("insert into exercises(id,category_id,name,measurement_type) values (?,919111,'Row','reps')", exercise)
        val dissolved = UUID.randomUUID()
        val kept = UUID.randomUUID()
        val entries = listOf(dissolved, dissolved, kept, kept).mapIndexed { index, group ->
            mapOf("exercise_id" to exercise, "template_exercise_id" to UUID.randomUUID(),
                "superset_id" to group, "rest_seconds" to index, "sets" to listOf(mapOf("reps" to 8)))
        }
        val templatePath = "/api/v1/programs/$program/workout-templates/$template"
        request(put(templatePath), json.writeValueAsString(mapOf("title" to "Session", "exercises" to entries)))
            .andExpect(status().isOk)
        request(post("/api/v1/programs/$program/activate")).andExpect(status().isOk)
        val key = UUID.randomUUID()
        val order = listOf(0, 2, 3, 1).map { entries[it].getValue("template_exercise_id") }
        fun submit(groups: List<UUID>) = request(post("/api/v1/workouts").header("Idempotency-Key", key),
            json.writeValueAsString(mapOf("template_id" to template, "exercise_order" to order, "dissolve_superset_ids" to groups)))

        submit(emptyList()).andExpect(status().isUnprocessableContent)
        for (invalid in listOf(listOf(UUID.randomUUID()), listOf(dissolved, dissolved))) {
            submit(invalid).andExpect(status().isUnprocessableContent)
                .andExpect(jsonPath("$.code").value("workout.start.supersets.invalid"))
        }
        val response = submit(listOf(dissolved)).andExpect(status().isCreated)
            .andExpect(jsonPath("$.plan.length()").value(4))
            .andExpect(jsonPath("$.plan[0].superset_id").doesNotExist())
            .andExpect(jsonPath("$.plan[3].superset_id").doesNotExist())
            .andExpect(jsonPath("$.plan[3].rest_seconds").value(1))
            .andExpect(jsonPath("$.plan[3].sets[0].reps").value(8))
            .andExpect(jsonPath("$.plan[1].superset_id").isNotEmpty())
            .andReturn().response
        val workout = json.readTree(response.contentAsString)
        org.junit.jupiter.api.Assertions.assertEquals(workout["plan"][1]["superset_id"], workout["plan"][2]["superset_id"])
        submit(listOf(dissolved)).andExpect(status().isCreated).andExpect(jsonPath("$.id").value(workout["id"].asString()))
        submit(listOf(dissolved, kept)).andExpect(status().isConflict).andExpect(jsonPath("$.code").value("workout.start.key.conflict"))
        request(get(templatePath)).andExpect(jsonPath("$.exercises[0].superset_id").value(dissolved.toString()))
            .andExpect(jsonPath("$.exercises[1].superset_id").value(dissolved.toString()))
    }

    @Test
    fun `discard active workout protects ownership and a delayed start cannot resurrect it`() {
        val program = draft()
        val template = schedule(program)
        request(post("/api/v1/programs/$program/activate")).andExpect(status().isOk)
        val key = UUID.randomUUID()
        fun retryStart() = request(post("/api/v1/workouts").header("Idempotency-Key", key), """{"template_id":"$template"}""")
        val response = retryStart().andExpect(status().isCreated).andReturn().response
        val workout = json.readTree(response.contentAsString)["id"].asString()
        val path = "/api/v1/workouts/$workout"
        val other = "other-${UUID.randomUUID()}"
        jdbc.update("insert into users(id, gender, weight_kg) values (?, 'male', 80)", other)
        mvc.perform(delete(path).with(jwt().jwt { it.subject(other) })).andExpect(status().isNotFound)
            .andExpect(jsonPath("$.code").value("workout.not_found"))
        request(delete(path)).andExpect(status().isNoContent)
        request(delete(path)).andExpect(status().isNotFound)
        request(get(path)).andExpect(status().isNotFound)
        retryStart().andExpect(status().isNotFound).andExpect(jsonPath("$.code").value("workout.not_found"))
        start(template)
    }

    @Test
    fun `HTTP creation has no agent and legacy dates are not inferred`() {
        val id = draft()
        val path = "/api/v1/programs"
        request(get("$path/$id")).andExpect(jsonPath("$.created_by").doesNotExist())
            .andExpect(jsonPath("$.created_at").isString).andExpect(jsonPath("$.changes").isEmpty)
        jdbc.update("update training_programs set created_at=null where id=?", UUID.fromString(id))
        request(get(path)).andExpect(jsonPath("$[0].created_at").doesNotExist())
            .andExpect(jsonPath("$[0].created_by").doesNotExist())
            .andExpect(jsonPath("$[0].original_prompt_preview").doesNotExist())
        request(get(path).param("created_by", "other")).andExpect(jsonPath("$.length()").value(0))
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun datasource(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { System.getenv("WORKOUT_INTEGRATION_DB_URL") }
        }
    }
}

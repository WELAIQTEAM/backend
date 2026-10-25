package fitai.backend.adapters.out.postgres.catalog

import fitai.backend.core.application.commands.catalog.CatalogConflict
import fitai.backend.core.application.commands.catalog.CatalogImportResult
import fitai.backend.core.application.commands.catalog.CatalogRuleViolation
import fitai.backend.core.domain.model.catalog.CatalogImportBatch
import fitai.backend.core.domain.model.catalog.Exercise
import fitai.backend.core.domain.model.catalog.ExerciseDefinition
import fitai.backend.core.domain.model.catalog.MuscleProfileInput
import fitai.backend.core.ports.catalog.CatalogRepository
import fitai.backend.shared.domain.getOrThrow
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class PostgresCatalogRepository(private val jdbc: JdbcTemplate) : CatalogRepository {
    private data class ExistingExercise(val id: UUID, val sourceId: Int?)

    override fun findForImport(requestedId: UUID?, sourceId: Int?): Exercise? {
        val bySource = sourceId?.let { findExercise("source_id", it) }
        val byId = requestedId?.let { findExercise("id", it) }
        if (bySource != null && requestedId != null && bySource.id != requestedId) throw CatalogConflict("Exercise ID conflicts with source ID")
        if (byId != null && sourceId != null && byId.sourceId != null && byId.sourceId != sourceId) throw CatalogConflict("Exercise source ID conflicts with ID")
        if (bySource != null && byId != null && bySource.id != byId.id) throw CatalogConflict("Exercise identity conflict")
        return (bySource ?: byId)?.let { loadExercise(it.id) }
    }

    override fun importCatalog(command: CatalogImportBatch): CatalogImportResult {
        command.categories.forEach { item ->
            jdbc.update("INSERT INTO exercise_categories(id, name) VALUES (?, ?) ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name", item.id, item.name)
        }
        command.categories.forEach { item ->
            if (item.parentCategoryId != null && !exists("SELECT 1 FROM exercise_categories WHERE id = ?", item.parentCategoryId)) {
                throw CatalogRuleViolation("Unknown parent category")
            }
            jdbc.update("UPDATE exercise_categories SET parent_category_id = ? WHERE id = ?", item.parentCategoryId, item.id)
        }

        command.muscles.forEach { item ->
            jdbc.update("INSERT INTO muscles(id, name) VALUES (?, ?) ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name", item.id, item.name)
        }
        command.muscles.forEach { item ->
            if (item.parentMuscleId != null && !exists("SELECT 1 FROM muscles WHERE id = ?", item.parentMuscleId)) {
                throw CatalogRuleViolation("Unknown parent muscle")
            }
            jdbc.update("UPDATE muscles SET parent_muscle_id = ? WHERE id = ?", item.parentMuscleId, item.id)
        }

        val imported = mutableListOf<Pair<UUID, Exercise>>()
        val seen = mutableSetOf<UUID>()
        var created = 0
        var updated = 0
        command.exercises.forEach { item ->
            if (!exists("SELECT 1 FROM exercise_categories WHERE id = ?", item.categoryId)) {
                throw CatalogRuleViolation("Unknown exercise category")
            }
            val byId = findExercise("id", item.id)
            if (byId != null && item.sourceId != null && byId.sourceId != null && byId.sourceId != item.sourceId) throw CatalogConflict("Exercise source ID conflicts with ID")
            val id = item.id
            if (!seen.add(id)) throw CatalogConflict("Exercise appears more than once in import")
            if (byId == null) {
                jdbc.update("INSERT INTO exercises(id, source_id, category_id, name, measurement_type, description, warning, instruction_text, img_url, video_url) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    id, item.sourceId, item.categoryId, item.name.value, item.measurementType.wireValue, item.description,
                    item.warning, item.instructionText, item.imgUrl, item.videoUrl)
                created++
            } else {
                jdbc.update("UPDATE exercises SET source_id = COALESCE(?, source_id), category_id = ?, name = ?, measurement_type = ?, description = ?, warning = ?, instruction_text = ?, img_url = ?, video_url = ? WHERE id = ?",
                    item.sourceId, item.categoryId, item.name.value, item.measurementType.wireValue, item.description,
                    item.warning, item.instructionText, item.imgUrl, item.videoUrl, id)
                updated++
            }
            imported.add(id to item)
        }

        imported.forEach { (id, item) ->
            item.muscles.forEach { profile ->
                if (!exists("SELECT 1 FROM muscles WHERE id = ?", profile.muscleId)) throw CatalogRuleViolation("Unknown exercise muscle")
            }
            jdbc.update("DELETE FROM exercise_muscles WHERE exercise_id = ?", id)
            item.muscles.forEach { profile ->
                jdbc.update("INSERT INTO exercise_muscles(exercise_id, muscle_id, profile_kind, display_percentage) VALUES (?, ?, ?, ?)",
                    id, profile.muscleId, profile.profileKind.wireValue, profile.displayPercentage)
            }
        }

        imported.forEach { (id, item) ->
            val targets = item.alternativeIds + item.alternativeSourceIds.map { sourceId ->
                findExercise("source_id", sourceId)?.id ?: throw CatalogRuleViolation("Unknown alternative source ID")
            }
            if (targets.size != targets.toSet().size || id in targets) throw CatalogRuleViolation("Duplicate or self-referencing alternative")
            targets.forEach { target ->
                if (!exists("SELECT 1 FROM exercises WHERE id = ?", target)) throw CatalogRuleViolation("Unknown alternative exercise")
            }
            jdbc.update("DELETE FROM exercise_alternatives WHERE exercise_id = ?", id)
            targets.forEachIndexed { position, target ->
                jdbc.update("INSERT INTO exercise_alternatives(exercise_id, alternative_exercise_id, position) VALUES (?, ?, ?)", id, target, position)
            }
        }
        return CatalogImportResult(created, updated)
    }

    private fun findExercise(column: String, value: Any): ExistingExercise? =
        jdbc.query("SELECT id, source_id FROM exercises WHERE $column = ?", { rs, _ ->
            ExistingExercise(rs.getObject("id", UUID::class.java), rs.getObject("source_id") as Int?)
        }, value).firstOrNull()

    private fun loadExercise(id: UUID): Exercise {
        val definition = jdbc.query(
            "SELECT source_id, category_id, name, measurement_type, description, warning, instruction_text, img_url, video_url FROM exercises WHERE id = ?",
            { rs, _ -> ExerciseDefinition(
                sourceId = rs.getObject("source_id") as Int?,
                categoryId = rs.getInt("category_id"),
                name = rs.getString("name"),
                measurementType = rs.getString("measurement_type"),
                description = rs.getString("description"),
                warning = rs.getString("warning"),
                instructionText = rs.getString("instruction_text"),
                imgUrl = rs.getString("img_url"),
                videoUrl = rs.getString("video_url"),
                muscles = emptyList(),
                alternativeIds = emptyList(),
                alternativeSourceIds = emptyList(),
            ) }, id,
        ).single()
        val profiles = jdbc.query(
            "SELECT muscle_id, profile_kind, display_percentage FROM exercise_muscles WHERE exercise_id = ?",
            { rs, _ -> MuscleProfileInput(
                rs.getInt("muscle_id"), rs.getString("profile_kind"), rs.getBigDecimal("display_percentage"),
            ) }, id,
        )
        val alternatives = jdbc.query(
            "SELECT alternative_exercise_id FROM exercise_alternatives WHERE exercise_id = ? ORDER BY position",
            { rs, _ -> rs.getObject("alternative_exercise_id", UUID::class.java) }, id,
        )
        return Exercise.create(id, definition.copy(muscles = profiles, alternativeIds = alternatives)).getOrThrow()
    }

    private fun exists(sql: String, value: Any): Boolean = jdbc.query(sql, { rs, _ -> rs.getInt(1) }, value).isNotEmpty()
}

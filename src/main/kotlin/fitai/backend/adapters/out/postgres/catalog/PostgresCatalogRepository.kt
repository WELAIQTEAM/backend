package fitai.backend.adapters.out.postgres.catalog

import fitai.backend.core.application.commands.catalog.CatalogImportResult
import fitai.backend.core.domain.model.catalog.CatalogImportBatch
import fitai.backend.core.domain.model.exercise.Exercise
import fitai.backend.core.ports.catalog.CatalogRepository
import fitai.backend.core.ports.catalog.ExerciseImportIdentity
import fitai.backend.shared.domain.DomainResult
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class PostgresCatalogRepository(
    private val jdbc: JdbcTemplate
) : CatalogRepository {
    override fun findForImport(requestedId: UUID?, sourceId: Int?): DomainResult<ExerciseImportIdentity?> {
        val bySource = sourceId?.let { findExercise("source_id", it) }
        val byId = requestedId?.let { findExercise("id", it) }
        if (bySource != null && requestedId != null && bySource.id != requestedId) {
            return DomainResult.failure("catalog.import.conflict", "Exercise ID conflicts with source ID")
        }
        if (byId != null && sourceId != null && byId.sourceId != null && byId.sourceId != sourceId) {
            return DomainResult.failure(
                "catalog.import.conflict",
                "Exercise source ID conflicts with ID"
            )
        }
        if (bySource != null && byId != null && bySource.id != byId.id) {
            return DomainResult.failure(
                "catalog.import.conflict",
                "Exercise identity conflict"
            )
        }
        return DomainResult.success(bySource ?: byId)
    }

    override fun importCatalog(command: CatalogImportBatch): DomainResult<CatalogImportResult> {
        command.categories.forEach { item ->
            jdbc.update(
                "INSERT INTO exercise_categories(id, name) VALUES (?, ?) ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name",
                item.id,
                item.name
            )
        }
        command.categories.forEach { item ->
            if (item.parentCategoryId != null && !exists(
                    "SELECT 1 FROM exercise_categories WHERE id = ?",
                    item.parentCategoryId
                )
            ) {
                return DomainResult.failure("catalog.import.invalid", "Unknown parent category")
            }
            jdbc.update(
                "UPDATE exercise_categories SET parent_category_id = ? WHERE id = ?",
                item.parentCategoryId,
                item.id
            )
        }

        command.muscles.forEach { item ->
            jdbc.update(
                "INSERT INTO muscles(id, name) VALUES (?, ?) ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name",
                item.id,
                item.name
            )
        }
        command.muscles.forEach { item ->
            if (item.parentMuscleId != null && !exists("SELECT 1 FROM muscles WHERE id = ?", item.parentMuscleId)) {
                return DomainResult.failure("catalog.import.invalid", "Unknown parent muscle")
            }
            jdbc.update("UPDATE muscles SET parent_muscle_id = ? WHERE id = ?", item.parentMuscleId, item.id)
        }

        val imported = mutableListOf<Pair<UUID, Exercise>>()
        val seen = mutableSetOf<UUID>()
        var created = 0
        var updated = 0
        command.exercises.forEach { item ->
            if (!exists("SELECT 1 FROM exercise_categories WHERE id = ?", item.categoryId)) {
                return DomainResult.failure("catalog.import.invalid", "Unknown exercise category")
            }
            val byId = findExercise("id", item.id)
            if (byId != null && item.sourceId != null && byId.sourceId != null && byId.sourceId != item.sourceId) {
                return DomainResult.failure(
                    "catalog.import.conflict",
                    "Exercise source ID conflicts with ID"
                )
            }
            val id = item.id
            if (!seen.add(id)) {
                return DomainResult.failure(
                    "catalog.import.conflict",
                    "Exercise appears more than once in import"
                )
            }
            if (byId == null) {
                jdbc.update(
                    "INSERT INTO exercises(id, source_id, category_id, name, measurement_type, description, warning, instruction_text, img_url, video_url, equipment) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    id,
                    item.sourceId,
                    item.categoryId,
                    item.name.value,
                    item.measurementType.wireValue,
                    item.description,
                    item.warning,
                    item.instructionText,
                    item.imgUrl,
                    item.videoUrl,
                    item.equipment,
                )
                created++
            } else {
                jdbc.update(
                    "UPDATE exercises SET source_id = COALESCE(?, source_id), category_id = ?, name = ?, measurement_type = ?, description = ?, warning = ?, instruction_text = ?, img_url = ?, video_url = ?, equipment = coalesce(?, equipment) WHERE id = ?",
                    item.sourceId, item.categoryId, item.name.value, item.measurementType.wireValue, item.description,
                    item.warning, item.instructionText, item.imgUrl, item.videoUrl, item.equipment, id
                )
                updated++
            }
            imported.add(id to item)
        }

        imported.forEach { (id, item) ->
            item.muscles.forEach { profile ->
                if (!exists(
                        "SELECT 1 FROM muscles WHERE id = ?",
                        profile.muscleId
                    )
                ) {
                    return DomainResult.failure("catalog.import.invalid", "Unknown exercise muscle")
                }
            }
            jdbc.update("DELETE FROM exercise_muscles WHERE exercise_id = ?", id)
            item.muscles.forEach { profile ->
                jdbc.update(
                    "INSERT INTO exercise_muscles(exercise_id, muscle_id, profile_kind, display_percentage) VALUES (?, ?, ?, ?)",
                    id, profile.muscleId, profile.profileKind.wireValue, profile.displayPercentage
                )
            }
        }

        imported.forEach { (id, item) ->
            val targets = item.alternativeIds + item.alternativeSourceIds.map { sourceId ->
                findExercise("source_id", sourceId)?.id
                    ?: return DomainResult.failure(
                        "catalog.import.invalid",
                        "Unknown alternative source ID"
                    )
            }
            if (targets.size != targets.toSet().size || id in targets) return DomainResult.failure(
                "catalog.import.invalid",
                "Duplicate or self-referencing alternative"
            )
            targets.forEach { target ->
                if (!exists("SELECT 1 FROM exercises WHERE id = ?", target)) {
                    return DomainResult.failure("catalog.import.invalid", "Unknown alternative exercise")
                }
            }
            jdbc.update("DELETE FROM exercise_alternatives WHERE exercise_id = ?", id)
            targets.forEachIndexed { position, target ->
                jdbc.update(
                    "INSERT INTO exercise_alternatives(exercise_id, alternative_exercise_id, position) VALUES (?, ?, ?)",
                    id,
                    target,
                    position
                )
            }
        }

        return DomainResult.success(CatalogImportResult(created, updated))
    }

    private fun findExercise(column: String, value: Any): ExerciseImportIdentity? =
        jdbc.query("SELECT id, source_id FROM exercises WHERE $column = ?", { rs, _ ->
            ExerciseImportIdentity(rs.getObject("id", UUID::class.java), rs.getObject("source_id") as Int?)
        }, value).firstOrNull()

    private fun exists(sql: String, value: Any): Boolean =
        jdbc.query(sql, { rs, _ -> rs.getInt(1) }, value).isNotEmpty()
}

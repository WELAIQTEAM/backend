package fitai.backend.adapters.`in`.http.catalog

import fitai.backend.core.application.commands.catalog.CatalogImportResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tools.jackson.databind.PropertyNamingStrategies
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.KotlinModule

class CatalogJsonTest {
    private val mapper = JsonMapper.builder()
        .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
        .addModule(KotlinModule.Builder().build())
        .build()

    @Test
    fun `python import payload accepts snake case and omitted optional fields`() {
        val request = mapper.readValue(
            """{"categories":[{"id":10,"name":"Strength"}],"muscles":[{"id":20,"name":"Back"}],"exercises":[{"source_id":30,"category_id":10,"name":"Row","measurement_type":"reps_weight","muscles":[{"muscle_id":20,"profile_kind":"overview","display_percentage":80}],"alternative_source_ids":[31]}]}""",
            CatalogImportRequest::class.java,
        )
        assertEquals(30, request.exercises.single().sourceId)
        assertEquals(20, request.exercises.single().muscles.single().muscleId)
        assertEquals(listOf(31), request.exercises.single().alternativeSourceIds)
        assertNull(request.exercises.single().id)
        assertTrue(request.exercises.single().alternativeIds.isEmpty())
        assertEquals("{\"created\":1,\"updated\":0}", mapper.writeValueAsString(CatalogImportResult(1, 0)))
    }
}

package fitai.backend.config

import fitai.backend.adapters.`in`.http.profile.ProfileController
import fitai.backend.core.application.commands.profile.SaveProfileCommandHandler
import fitai.backend.core.application.queries.profile.GetProfileQueryHandler
import org.junit.jupiter.api.Test
import org.springdoc.core.configuration.SpringDocConfiguration
import org.springdoc.core.properties.SpringDocConfigProperties
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.ImportAutoConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(ProfileController::class)
@AutoConfigureMockMvc(addFilters = false)
@Import(OpenApiConfig::class)
@ImportAutoConfiguration(SpringDocConfiguration::class, SpringDocConfigProperties::class, SpringDocWebMvcConfiguration::class)
class OpenApiNamingTest {
    @Autowired lateinit var mvc: MockMvc
    @MockitoBean lateinit var getProfile: GetProfileQueryHandler
    @MockitoBean lateinit var saveProfile: SaveProfileCommandHandler

    @Test
    fun `profile schemas use snake case`() {
        mvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.components.schemas.SaveProfileRequest.properties.weight_kg").exists())
            .andExpect(jsonPath("$.components.schemas.SaveProfileRequest.properties.max_push_ups").exists())
            .andExpect(jsonPath("$.components.schemas.UserProfileResponse.properties.bench_press_kg").exists())
            .andExpect(jsonPath("$.components.schemas.UserProfileResponse.properties.squat_kg").exists())
            .andExpect(jsonPath("$.components.schemas.UserProfileResponse.properties.weightKg").doesNotExist())
    }
}

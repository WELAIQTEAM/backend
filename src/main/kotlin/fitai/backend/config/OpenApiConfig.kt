package fitai.backend.config

import com.fasterxml.jackson.databind.PropertyNamingStrategies
import io.swagger.v3.core.jackson.ModelResolver
import org.springdoc.core.properties.SpringDocConfigProperties
import org.springdoc.core.providers.ObjectMapperProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class OpenApiConfig {
    @Bean
    fun snakeCaseModelResolver(
        mapperProvider: ObjectMapperProvider,
        properties: SpringDocConfigProperties,
    ): ModelResolver = ModelResolver(
        mapperProvider.jsonMapper().copy().setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE),
    ).openapi31(properties.isOpenapi31)
}

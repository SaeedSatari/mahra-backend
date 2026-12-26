package com.mahra.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class OpenApiConfig {
    @Bean
    OpenAPI mahraOpenApi() {
        return new OpenAPI().info(new Info()
                .title("MAHRA API")
                .version("v1")
                .description("Persian handmade carpet marketplace. All endpoints live under /api/v1; "
                        + "breaking changes ship under a new major path (/api/v2)."));
    }
}

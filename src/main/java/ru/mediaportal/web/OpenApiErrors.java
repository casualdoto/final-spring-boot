package ru.mediaportal.web;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiErrors {
    @Bean
    OpenApiCustomizer publicErrors() {
        return api -> {
            if (api.getComponents() == null) {
                api.setComponents(new Components());
            }
            ModelConverters.getInstance().readAll(ApiError.class).forEach(api.getComponents()::addSchemas);

            api.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) -> {
                ApiResponses responses = operation.getResponses();
                if (path.endsWith("/{id}") || method == PathItem.HttpMethod.POST) {
                    add(responses, "400", "Invalid request");
                }
                if (path.endsWith("/{id}")) {
                    add(responses, "404", "Content not found");
                }
                if (path.equals("/api/content/popular")) {
                    add(responses, "503", "Popularity ranking unavailable");
                }
            }));
        };
    }

    private void add(ApiResponses responses, String code, String description) {
        responses.addApiResponse(code, new ApiResponse().description(description).content(
                new Content().addMediaType("application/json", new MediaType()
                        .schema(new Schema<>().$ref("#/components/schemas/ApiError")))));
    }
}

package com.futuremedia.config;

import com.fasterxml.jackson.databind.MapperFeature;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class JacksonConfig {

    /**
     * Public responses use a Jackson view to hide the vacancy hiring inbox.
     * Fields without a view stay visible.
     */
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jsonViewsIncludeUnannotatedFields() {
        return builder -> builder.featuresToEnable(MapperFeature.DEFAULT_VIEW_INCLUSION);
    }
}

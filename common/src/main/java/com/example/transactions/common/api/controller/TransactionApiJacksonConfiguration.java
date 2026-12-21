package com.example.transactions.common.api.controller;

import com.fasterxml.jackson.databind.DeserializationFeature;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Configures the shared API mapper to preserve exact decimal values in untyped request fields. */
@Configuration
public class TransactionApiJacksonConfiguration {
    /** Deserializes untyped floating-point JSON values as {@code BigDecimal}. */
    @Bean
    Jackson2ObjectMapperBuilderCustomizer preserveDecimalPrecision() {
        return builder -> builder.featuresToEnable(
                DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    }
}

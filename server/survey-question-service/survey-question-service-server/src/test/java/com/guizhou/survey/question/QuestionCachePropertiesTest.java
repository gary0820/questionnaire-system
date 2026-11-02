package com.guizhou.survey.question;

import com.guizhou.survey.question.config.QuestionCacheProperties;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 配置绑定与容量边界，不连接 Nacos。@author question @since 2026-11-01 */
class QuestionCachePropertiesTest {
    @Test
    void nacosPropertyNamesBindAndDefaultsAreValid() {
        var source = new MapConfigurationPropertySource(Map.of(
                "survey.question.cache.ttl-seconds", "3600",
                "survey.question.cache.ttl-jitter-seconds", "60",
                "survey.question.cache.max-concurrent-loads", "2",
                "survey.question.cache.load-wait-millis", "2000"));
        var properties = new Binder(source).bind("survey.question.cache",
                Bindable.of(QuestionCacheProperties.class)).get();
        assertEquals(3600, properties.getTtlSeconds());
        assertEquals(60, properties.getTtlJitterSeconds());
        assertEquals(2, properties.getMaxConcurrentLoads());
        assertEquals(2000, properties.getLoadWaitMillis());
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertTrue(factory.getValidator().validate(new QuestionCacheProperties()).isEmpty());
        }
    }

    @Test
    void invalidCapacityAndExpiryAreRejected() {
        var properties = new QuestionCacheProperties();
        properties.setMaxConcurrentLoads(0);
        properties.setTtlSeconds(0);
        properties.setTtlJitterSeconds(-1);
        properties.setLoadWaitMillis(0);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertFalse(factory.getValidator().validate(properties).isEmpty());
            assertEquals(4, factory.getValidator().validate(properties).size());
        }
    }
}

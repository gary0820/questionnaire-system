package com.guizhou.survey.question;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.guizhou.survey.question.api.client.QuestionClientConfiguration;
import com.guizhou.survey.question.api.client.QuestionClientFallbackFactory;
import com.guizhou.survey.question.component.QuestionnaireCacheListener;
import com.guizhou.survey.question.component.QuestionnaireSelectionCacheInvalidator;
import com.guizhou.survey.question.event.QuestionnaireChangedEvent;
import com.guizhou.survey.question.service.QuestionnairePaperService;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.io.IOException;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

/** XML和Feign装配验证，不连接MySQL、Nacos或Redis。@author question @since 2026-10-31 */
class QuestionInfrastructureTest {
    @Test
    void mapperXmlParsesWithExplicitResultMaps() throws Exception {
        MybatisConfiguration configuration = new MybatisConfiguration();
        for (String resource : new String[]{"mapper/QuestionnaireMapper.xml", "mapper/QuestionRuleMapper.xml"}) {
            try (var stream = Resources.getResourceAsStream(resource)) {
                new XMLMapperBuilder(stream, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }
        assertEquals(1, configuration.getMappedStatement(
                "com.guizhou.survey.question.mapper.QuestionnaireMapper.selectListWithCounts")
                .getResultMaps().size());
        String sql = configuration.getMappedStatement(
                        "com.guizhou.survey.question.mapper.QuestionnaireMapper.selectListWithCounts")
                .getBoundSql(null).getSql().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        assertTrue(sql.contains("order by qn.sort_no, qn.id"));
        assertFalse(sql.contains("where"));
        assertFalse(sql.contains("limit"));
    }

    @Test
    void fallbackFactoryIsRegisteredWithoutScanningOtherServicePackages() {
        try (var context = new AnnotationConfigApplicationContext(QuestionClientConfiguration.class)) {
            var fallback = context.getBean(QuestionClientFallbackFactory.class).create(new IOException("offline"));
            assertEquals(503, fallback.questions(1).getCode());
            assertEquals(503, fallback.paper(1).getCode());
        }
    }

    @Test
    void committedDatabaseChangeDoesNotBecomeFakeFailureWhenCacheRefreshFails() {
        QuestionnairePaperService papers = mock(QuestionnairePaperService.class);
        QuestionnaireSelectionCacheInvalidator selectionCache = mock(QuestionnaireSelectionCacheInvalidator.class);
        doThrow(new IllegalStateException("offline")).when(papers).refresh(1);
        var listener = new QuestionnaireCacheListener(papers, selectionCache,
                mock(org.springframework.data.redis.core.StringRedisTemplate.class));
        assertDoesNotThrow(() -> listener.onChanged(new QuestionnaireChangedEvent(1)));
        org.mockito.Mockito.verify(selectionCache).evictAllAfterCommit();
    }
}

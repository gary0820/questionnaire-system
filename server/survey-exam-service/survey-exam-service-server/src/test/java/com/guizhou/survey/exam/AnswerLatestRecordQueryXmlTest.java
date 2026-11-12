package com.guizhou.survey.exam;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AnswerLatestRecordQueryXmlTest {
    private static Configuration configuration;

    @BeforeAll
    static void parseMappers() throws IOException {
        configuration = new Configuration();
        parse("mapper/AnswerMapper.xml");
        parse("mapper/AnswerReportMapper.xml");
    }

    @Test
    void exportRowsTakeLatestBeforePagination() {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", 1L);
        params.put("questionnaireId", 9);
        params.put("realName", null);
        params.put("schoolName", null);
        params.put("city", null);
        params.put("county", null);
        params.put("cutoff", LocalDateTime.now());
        params.put("afterTime", LocalDateTime.now());
        params.put("afterId", 10L);
        params.put("limit", 50);
        String sql = boundSql("com.guizhou.survey.exam.mapper.AnswerMapper.selectExportRowsAfter", params);
        assertThat(sql).contains("MAX(a.create_time)", "GROUP BY a.user_id, a.questionnaire_id",
                "a.create_time = latest.latest_time", "ORDER BY a.create_time DESC");
    }

    @Test
    void exportCountUsesLatestRows() {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", 1L);
        params.put("questionnaireId", 9);
        params.put("realName", null);
        params.put("schoolName", null);
        params.put("city", null);
        params.put("county", null);
        String sql = boundSql("com.guizhou.survey.exam.mapper.AnswerMapper.countByProfile", params);
        assertThat(sql).contains("COUNT(DISTINCT a.user_id)");
    }

    @Test
    void submissionTrendUsesLatestRows() {
        Map<String, Object> params = new HashMap<>();
        params.put("questionnaireId", 9);
        params.put("userIds", List.of(1L, 2L));
        params.put("from", LocalDateTime.now().minusDays(1));
        params.put("to", LocalDateTime.now());
        params.put("bucket", "hour");
        String sql = boundSql("com.guizhou.survey.exam.mapper.AnswerReportMapper.selectScopedTrend", params);
        assertThat(sql).contains("MAX(a.create_time)", "GROUP BY a.user_id",
                "latest.latest_time", "GROUP BY bucket");
    }

    private static void parse(String resource) throws IOException {
        try (InputStream input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
    }

    private String boundSql(String statement, Map<String, Object> params) {
        return configuration.getMappedStatement(statement).getBoundSql(params).getSql()
                .replaceAll("\\s+", " ");
    }
}

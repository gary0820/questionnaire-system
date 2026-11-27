package com.guizhou.survey.exam;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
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
        parse("mapper/UnsubmittedAnswerMapper.xml");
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
        params.put("scopes", null);
        params.put("cutoff", LocalDateTime.now());
        params.put("afterTime", LocalDateTime.now());
        params.put("afterId", 10L);
        params.put("limit", 50);
        String sql = boundSql("com.guizhou.survey.exam.mapper.AnswerMapper.selectExportRowsAfter", params);
        assertThat(sql).contains("MAX(a.create_time)", "GROUP BY a.user_id, a.questionnaire_id",
                "a.create_time = latest.latest_time", "ORDER BY a.create_time DESC");
    }

    @Test
    void answerListDedupUsesLooseIndexScanInsteadOfAntijoin() {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", null);
        params.put("questionnaireId", null);
        params.put("offset", 0L);
        params.put("limit", 10);
        String sql = boundSql(
                "com.guizhou.survey.exam.mapper.AnswerMapper.selectLatestIdsPage", params);
        assertThat(sql).contains("MAX(a.create_time)", "GROUP BY a.user_id, a.questionnaire_id",
                "MAX(a.id) AS latest_id", "ORDER BY t.latest_time DESC, t.latest_id DESC")
                .doesNotContain("NOT EXISTS");
    }

    @Test
    void duplicateExportQueryReadsRawHistoryWithoutLatestSubquery() {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", null);
        params.put("questionnaireId", 9);
        params.put("cutoff", LocalDateTime.now());
        params.put("afterTime", null);
        params.put("afterId", null);
        params.put("limit", 50);
        String sql = boundSql(
                "com.guizhou.survey.exam.mapper.AnswerMapper.selectAllExportAnswersAfter", params);
        assertThat(sql).doesNotContain("MAX(a.create_time)", "GROUP BY a.user_id")
                .contains("ORDER BY a.create_time DESC, a.id DESC");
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
        params.put("scopes", null);
        String sql = boundSql("com.guizhou.survey.exam.mapper.AnswerMapper.countByProfile", params);
        assertThat(sql).contains("COUNT(DISTINCT a.user_id)");
    }

    @Test
    void submittedCountAppliesSchoolScopeAndFailsClosedForEmptyScope() {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", null);
        params.put("questionnaireId", null);
        params.put("realName", null);
        params.put("schoolName", null);
        params.put("city", null);
        params.put("county", null);
        params.put("scopes", List.of(new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "六盘水市钟山区第80中学", null, null, "S100")));
        String scoped = boundSql(
                "com.guizhou.survey.exam.mapper.AnswerMapper.countRowsByProfile", params);
        assertThat(scoped).contains("u.school_id = ?");

        params.put("scopes", List.of());
        String empty = boundSql(
                "com.guizhou.survey.exam.mapper.AnswerMapper.countRowsByProfile", params);
        assertThat(empty).contains("1 = 0");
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

    @Test
    void unscopedTrendUsesLatestRowsAndEligibleRoster() {
        Map<String, Object> params = new HashMap<>();
        params.put("questionnaireId", 9);
        params.put("from", null);
        params.put("to", null);

        for (String statement : List.of("selectTrendByHour", "selectTrendByDay")) {
            String sql = boundSql(
                    "com.guizhou.survey.exam.mapper.AnswerReportMapper." + statement, params);
            assertThat(sql).contains(
                    "FORCE INDEX(idx_questionnaire_user_time)",
                    "MAX(a.create_time)",
                    "GROUP BY a.user_id",
                    "JOIN survey_auth.exam_user AS u",
                    "u.status = 1",
                    "JOIN survey_auth.exam_role_questionnaire AS m",
                    "m.questionnaire_id = ?");
        }
    }

    @Test
    void participantsUseOneDeduplicatedAggregate() {
        Map<String, Object> params = new HashMap<>();
        params.put("questionnaireId", 9);
        String sql = boundSql(
                "com.guizhou.survey.exam.mapper.AnswerReportMapper.selectQuestionnaireAggregate", params);
        assertThat(sql).contains("SUM(t.submit_count)", "COUNT(*) AS submitted_people",
                "CASE WHEN t.submit_count >= 2", "GROUP BY a.user_id",
                "JOIN survey_auth.exam_user AS u", "u.status = 1",
                "JOIN survey_auth.exam_role_questionnaire AS m", "m.questionnaire_id = ?");
    }

    @Test
    void submittedRegionCountsDeduplicatesAndGroupsTheEligibleRosterInSql() {
        Map<String, Object> params = new HashMap<>();
        params.put("questionnaireId", 9);

        String sql = boundSql(
                "com.guizhou.survey.exam.mapper.AnswerReportMapper.selectSubmittedRegionCounts", params)
                .replaceAll("\\s+", " ");

        assertThat(sql).contains(
                "SELECT u.city, u.county, COUNT(*)",
                "SELECT DISTINCT a.user_id",
                "FORCE INDEX(idx_questionnaire_user)",
                "a.questionnaire_id = ?",
                "a.user_id > 0",
                "JOIN survey_auth.exam_user AS u",
                "u.id = submitted.user_id",
                "u.status = 1",
                "JOIN survey_auth.exam_role_questionnaire AS m",
                "m.role_id = u.role_id",
                "m.questionnaire_id = ?",
                "GROUP BY u.city, u.county")
                .doesNotContain("LIMIT");
    }

    @Test
    void scopedSchoolProgressCountsEachEligibleUserOnceWithinTheAuthorizedSchools() {
        Map<String, Object> params = new HashMap<>();
        params.put("questionnaireId", 9);
        params.put("schoolIds", List.of("S1", "S2"));
        String statement = "com.guizhou.survey.exam.mapper.AnswerReportMapper.selectScopedSchoolSubmittedCounts";

        assertThat(boundSql(statement, params).replaceAll("\\s+", " ")).contains(
                "SELECT u.school_id AS schoolId, COUNT(*) AS submitted",
                "u.status = 1", "m.role_id = u.role_id", "m.questionnaire_id = ?",
                "u.school_id IN", "AND EXISTS", "a.questionnaire_id = m.questionnaire_id",
                "a.user_id = u.id", "GROUP BY u.school_id");
        params.put("schoolIds", List.of());
        assertThat(boundSql(statement, params)).contains("AND 1 = 0");
    }

    @Test
    void scopedStatsQueryAllSchoolsOnceAndDeduplicatesByUser() {
        Map<String, Object> params = new HashMap<>();
        params.put("questionnaireId", 9);
        params.put("scopes", List.of(
                new SchoolScopeVO(1L, "甲市", "甲县", "甲校", 10L, null, "S1"),
                new SchoolScopeVO(2L, "甲市", "乙县", "乙校", 20L, null, "S2")));
        String sql = boundSql(
                "com.guizhou.survey.exam.mapper.AnswerReportMapper.selectScopedUserStats", params);
        assertThat(sql).contains("m.questionnaire_id = ?", "u.school_id = ?",
                        "GROUP BY u.school_id, u.city, u.county, u.school_name, a.user_id")
                .contains(" OR ");
    }

    @Test
    void unsubmittedCountUsesScopedAnsweredSubqueryInsteadOfPerUserAntiJoin() {
        Map<String, Object> params = new HashMap<>();
        params.put("questionnaireId", 13);
        params.put("roleId", 7);
        params.put("scopes", List.of(new SchoolScopeVO(
                100L, "铜仁市", "碧江区", "铜仁市碧江区第198学校", null, null, "S198")));

        String sql = boundSql(
                "com.guizhou.survey.exam.mapper.UnsubmittedAnswerMapper.countAnsweredByRole", params);

        assertThat(sql).contains("COUNT(DISTINCT a.user_id)", "u.school_id = ?")
                .doesNotContain("NOT EXISTS");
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

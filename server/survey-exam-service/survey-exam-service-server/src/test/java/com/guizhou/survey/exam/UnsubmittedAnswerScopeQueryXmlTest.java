package com.guizhou.survey.exam;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 未答卷 SQL 必须把授权学校范围与空范围失败关闭落实到数据库条件。 */
class UnsubmittedAnswerScopeQueryXmlTest {
    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() throws IOException {
        configuration = new Configuration();
        try (InputStream input = Resources.getResourceAsStream(
                "mapper/UnsubmittedAnswerMapper.xml")) {
            new XMLMapperBuilder(
                    input,
                    configuration,
                    "mapper/UnsubmittedAnswerMapper.xml",
                    configuration.getSqlFragments()).parse();
        }
    }

    @Test
    void schoolScopeAddsExactOrganizationCondition() {
        String sql = boundSql("selectPageByRole", List.of(
                new SchoolScopeVO(100L, "六盘水市", "钟山区", "第80中学", null)));

        assertThat(sql).contains(
                "u.city = ?",
                "u.county = ?",
                "u.school_name = ?");
        assertThat(configuration.getMappedStatement(
                        "com.guizhou.survey.exam.mapper.UnsubmittedAnswerMapper.selectPageByRole")
                .getBoundSql(params(List.of(
                        new SchoolScopeVO(100L, "六盘水市", "钟山区", "第80中学", null))))
                .getParameterMappings())
                .extracting(mapping -> mapping.getProperty())
                .contains(
                        "__frch_scope_0.city",
                        "__frch_scope_0.county",
                        "__frch_scope_0.school");
    }

    @Test
    void emptyScopeFailsClosedInsteadOfQueryingAllSchools() {
        String sql = boundSql("selectPageByRole", List.of());

        assertThat(sql).contains("AND 1 = 0");
    }

    @Test
    void unrestrictedAdminKeepsOriginalQuery() {
        String sql = boundSql("selectPageByRole", null);

        assertThat(sql).doesNotContain("u.city =", "AND 1 = 0");
    }

    @Test
    void unrestrictedAdminReadsQuestionnaireIdsWithoutJoiningExamUser() {
        String sql = boundSql("selectMappedQuestionnaireIds", null);

        assertThat(sql).doesNotContain("exam_user", "u.status");
        assertThat(sql).contains("survey_auth.exam_role_questionnaire");
    }

    @Test
    void scopedAdminStillJoinsExamUserForQuestionnaireIds() {
        String sql = boundSql("selectMappedQuestionnaireIds", List.of(
                new SchoolScopeVO(100L, "六盘水市", "钟山区", "第80中学", null)));

        assertThat(sql).contains("exam_user", "u.status = 1", "u.school_name");
    }

    private String boundSql(String statement, List<SchoolScopeVO> scopes) {
        return configuration.getMappedStatement(
                        "com.guizhou.survey.exam.mapper.UnsubmittedAnswerMapper." + statement)
                .getBoundSql(params(scopes)).getSql().replaceAll("\\s+", " ");
    }

    private Map<String, Object> params(List<SchoolScopeVO> scopes) {
        Map<String, Object> params = new HashMap<>();
        params.put("questionnaireId", 1);
        params.put("roleId", 1);
        params.put("scopes", scopes);
        params.put("realName", null);
        params.put("city", null);
        params.put("county", null);
        params.put("schoolName", null);
        params.put("offset", 0L);
        params.put("limit", 10);
        return params;
    }
}

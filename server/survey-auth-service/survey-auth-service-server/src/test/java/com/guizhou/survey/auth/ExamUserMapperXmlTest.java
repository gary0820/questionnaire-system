package com.guizhou.survey.auth;

import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.entity.ExamUser;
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

class ExamUserMapperXmlTest {

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() throws IOException {
        configuration = new Configuration();
        String resource = "mapper/ExamUserMapper.xml";
        try (InputStream input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
    }

    @Test
    void keywordCountUsesIndexableBranches() {
        ExamUserPageDTO dto = new ExamUserPageDTO();
        dto.setKeyword("孙");
        dto.setStatus(1);

        String sql = boundSql("countWithRole", dto);

        assertThat(sql).contains("UNION", "u.username LIKE", "u.real_name LIKE", "u.status = ?");
    }

    @Test
    void plainCountStaysSingleTable() {
        String sql = boundSql("countWithRole", new ExamUserPageDTO());

        assertThat(sql).contains("FROM exam_user u").doesNotContain("UNION");
    }

    @Test
    void reversePageReadsFromTheOppositeEnd() {
        String id = "com.guizhou.survey.auth.mapper.ExamUserMapper.selectPageIdsWithRole";
        Map<String, Object> params = new HashMap<>();
        params.put("dto", new ExamUserPageDTO());
        params.put("offset", 0L);
        params.put("limit", 9);
        params.put("reverse", true);
        params.put("usernameUpper", null);
        params.put("anchorUserId", null);

        String sql = configuration.getMappedStatement(id).getBoundSql(params).getSql();

        assertThat(sql).contains("ORDER BY u.id ASC", "LIMIT ? OFFSET ?");
    }

    @Test
    void scopedCountAndPageFilterByExactSchoolIdentity() {
        Map<String, Object> params = new HashMap<>();
        params.put("dto", new ExamUserPageDTO());
        params.put("usernameUpper", null);
        params.put("schoolScopes",
                List.of(new SchoolScopeVO(10L, "贵阳市", "云岩区", "测试小学", null, null, "S10")));

        String countSql = configuration.getMappedStatement(
                "com.guizhou.survey.auth.mapper.ExamUserMapper.countWithRoleScoped")
                .getBoundSql(params).getSql().replaceAll("\\s+", " ");
        assertThat(countSql).contains("u.school_id = ?");

        params.put("offset", 0L);
        params.put("limit", 20);
        params.put("reverse", false);
        params.put("anchorUserId", null);
        String pageSql = configuration.getMappedStatement(
                "com.guizhou.survey.auth.mapper.ExamUserMapper.selectPageIdsWithRoleScoped")
                .getBoundSql(params).getSql().replaceAll("\\s+", " ");
        assertThat(pageSql).contains("u.school_id = ?", "ORDER BY u.id DESC");
    }

    @Test
    void roleUserCountsUseIndexableSchoolIdentity() {
        Map<String, Object> params = Map.of("schoolScopes",
                List.of(new SchoolScopeVO(10L, "贵阳市", "云岩区", "测试小学", null, null, "S10")));
        String sql = configuration.getMappedStatement(
                "com.guizhou.survey.auth.mapper.ExamUserMapper.countByRole")
                .getBoundSql(params).getSql().replaceAll("\\s+", " ");

        assertThat(sql).contains("u.school_id = ?", "GROUP BY u.role_id")
                .doesNotContain("CAST(");
    }

    @Test
    void expectedRegionCountsUseRoleStatusOrgCoveringIndex() {
        Map<String, Object> params = Map.of("questionnaireId", 9);
        for (String statement : List.of("countByCity", "countByCounty")) {
            String sql = configuration.getMappedStatement(
                            "com.guizhou.survey.auth.mapper.ExamUserMapper." + statement)
                    .getBoundSql(params).getSql().replaceAll("\\s+", " ");
            assertThat(sql).contains(
                    "FORCE INDEX(idx_user_role_status_org_id)", "m.questionnaire_id = ?");
        }
    }

    @Test
    void importBatchesUseOneStatementAndProtectExistingCredentials() {
        ExamUser user = new ExamUser();
        user.setId(1L);
        user.setUsername("u1");
        user.setPassword("123456");
        user.setRealName("张三");
        user.setSchoolName("测试小学");
        user.setCity("贵阳市");
        user.setCounty("云岩区");
        user.setGrade("五年级");
        user.setRoleId(2);
        user.setStatus(1);
        Map<String, Object> params = Map.of("users", List.of(user));

        String insertSql = configuration.getMappedStatement(
                        "com.guizhou.survey.auth.mapper.ExamUserMapper.batchInsert")
                .getBoundSql(params).getSql().replaceAll("\\s+", " ");
        assertThat(insertSql).contains(
                "INSERT INTO exam_user", "school_id", "VALUES", "(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");

        String upsertSql = configuration.getMappedStatement(
                        "com.guizhou.survey.auth.mapper.ExamUserMapper.batchUpsert")
                .getBoundSql(params).getSql().replaceAll("\\s+", " ");
        assertThat(upsertSql).contains(
                "ON DUPLICATE KEY UPDATE",
                "school_id = CASE",
                "WHEN VALUES(school_id) IS NOT NULL THEN VALUES(school_id)",
                "real_name = COALESCE(VALUES(real_name), real_name)",
                "role_id = VALUES(role_id)");
        String updateClause = upsertSql.substring(upsertSql.indexOf("ON DUPLICATE KEY UPDATE"));
        assertThat(updateClause).doesNotContain("password =", "status =", "username =");
    }

    @Test
    void schoolIdentityLookupGroupsByExactText() {
        Map<String, Object> params = Map.of("schoolIds", List.of("S10", "S11"));
        String sql = configuration.getMappedStatement(
                        "com.guizhou.survey.auth.mapper.ExamUserMapper.listSchoolIdentities")
                .getBoundSql(params).getSql().replaceAll("\\s+", " ");

        assertThat(sql).contains(
                "WHERE u.school_id IN ( ? , ? )",
                "GROUP BY u.school_id, HEX(u.city), HEX(u.county), HEX(u.school_name)");
    }

    private String boundSql(String statement, ExamUserPageDTO dto) {
        String id = "com.guizhou.survey.auth.mapper.ExamUserMapper." + statement;
        Map<String, Object> params = new HashMap<>();
        params.put("dto", dto);
        params.put("usernameUpper", null);
        return configuration.getMappedStatement(id).getBoundSql(params).getSql();
    }
}

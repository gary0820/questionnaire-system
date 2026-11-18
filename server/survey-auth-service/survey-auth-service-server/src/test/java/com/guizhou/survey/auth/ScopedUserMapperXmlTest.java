package com.guizhou.survey.auth;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 学校问卷选项查询必须命中机构复合索引，不能在百万级名单上全量扫描。 */
class ScopedUserMapperXmlTest {

    @Test
    void questionnaireIdsUsesExistsAndSchoolCompositeIndex() throws Exception {
        Configuration configuration = configuration();
        Map<String, Object> params = new HashMap<>();
        params.put("scope", new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "六盘水市钟山区第80中学", null));

        String sql = configuration.getMappedStatement(
                        "com.guizhou.survey.auth.mapper.ScopedUserMapper.questionnaireIds")
                .getBoundSql(params).getSql().replaceAll("\\s+", " ");

        assertThat(sql).contains(
                "WHERE EXISTS",
                "FORCE INDEX(idx_user_city_county_school)",
                "u.city = ?",
                "u.county = ?",
                "u.school_name = ?",
                "ORDER BY m.questionnaire_id");
    }

    @Test
    void scopedCountsUseOneRoleOrgQueryAndIdsKeepSchoolIndex() throws Exception {
        Configuration configuration = configuration();
        SchoolScopeVO school = new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "六盘水市钟山区第80中学", null);
        Map<String, Object> params = new HashMap<>();
        params.put("questionnaireId", 9);
        params.put("scope", school);
        params.put("scopes", List.of(school));
        params.put("afterId", 0L);

        String countSql = configuration.getMappedStatement(
                        "com.guizhou.survey.auth.mapper.ScopedUserMapper.countsByScopes")
                .getBoundSql(params).getSql().replaceAll("\\s+", " ");
        String idsSql = configuration.getMappedStatement(
                        "com.guizhou.survey.auth.mapper.ScopedUserMapper.ids")
                .getBoundSql(params).getSql().replaceAll("\\s+", " ");

        assertThat(countSql).contains(
                "FORCE INDEX(idx_user_city_county_school)",
                "LEFT JOIN survey_auth.exam_role_questionnaire",
                "m.questionnaire_id = ?",
                "COUNT(*) AS active_count",
                "GROUP BY u.city, u.county, u.school_name");
        assertThat(idsSql).contains("FORCE INDEX(idx_user_city_county_school)");
    }

    private Configuration configuration() throws Exception {
        Configuration configuration = new Configuration();
        String resource = "mapper/ScopedUserMapper.xml";
        try (InputStream input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(
                    input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        return configuration;
    }
}

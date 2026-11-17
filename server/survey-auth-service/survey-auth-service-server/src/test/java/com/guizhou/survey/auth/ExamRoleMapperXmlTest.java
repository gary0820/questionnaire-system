package com.guizhou.survey.auth;

import com.guizhou.survey.auth.entity.ExamRole;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ExamRoleMapperXmlTest {
    @Test
    void roleLockUsesExplicitColumnsAndMapsEveryRoleField() throws Exception {
        Configuration configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(false);
        String resource = "mapper/ExamRoleMapper.xml";
        try (var input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }

        var statement = configuration.getMappedStatement(
                "com.guizhou.survey.auth.mapper.ExamRoleMapper.selectForUpdate");
        String sql = statement.getBoundSql(Map.of("id", 1)).getSql().replaceAll("\\s+", " ");
        assertThat(sql).contains("SELECT id, code, name, sort_no, status, create_time",
                "FROM exam_role", "WHERE id = ?", "FOR UPDATE").doesNotContain("SELECT *");
        var resultMap = statement.getResultMaps().getFirst();
        assertThat(resultMap.getType()).isEqualTo(ExamRole.class);
        assertThat(resultMap.getResultMappings()).extracting("property")
                .containsExactly("id", "code", "name", "sortNo", "status", "createTime");
    }
}

package com.guizhou.survey.auth;

import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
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

    private String boundSql(String statement, ExamUserPageDTO dto) {
        String id = "com.guizhou.survey.auth.mapper.ExamUserMapper." + statement;
        Map<String, Object> params = new HashMap<>();
        params.put("dto", dto);
        params.put("usernameUpper", null);
        return configuration.getMappedStatement(id).getBoundSql(params).getSql();
    }
}

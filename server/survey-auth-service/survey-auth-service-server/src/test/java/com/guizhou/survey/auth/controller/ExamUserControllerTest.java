package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.auth.service.ImportTemplateService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** 导入模板必须由后端接口下发，且列顺序与导入契约一致。 */
class ExamUserControllerTest {

    private final ExamUserController controller = new ExamUserController(
            mock(ExamUserService.class), new ImportTemplateService());

    @Test
    void rosterTemplateReturnsNineColumnsAsUtf8Csv() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.downloadRosterImportTemplate(response);

        assertTrue(response.getContentType().startsWith("text/csv"));
        assertTrue(response.getHeader("Content-Disposition").contains("filename*=utf-8''"));
        assertEquals("\uFEFF账号,密码,姓名,角色码,学校,年级,市,区,学校ID\r\n",
                response.getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void schoolIdTemplateReturnsTwoColumnsAsUtf8Csv() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.downloadSchoolIdImportTemplate(response);

        assertTrue(response.getContentType().startsWith("text/csv"));
        assertEquals("\uFEFF账号,学校ID\r\n", response.getContentAsString(StandardCharsets.UTF_8));
    }
}

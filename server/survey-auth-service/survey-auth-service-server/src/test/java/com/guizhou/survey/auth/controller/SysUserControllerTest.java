package com.guizhou.survey.auth.controller;

import com.alibaba.excel.EasyExcel;
import com.guizhou.survey.auth.api.vo.SchoolAccountExportRowVO;
import com.guizhou.survey.auth.service.SysUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.ByteArrayInputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/** 学校管理员账号导出必须返回真正的 XLSX，并只包含约定列。 */
@ExtendWith(MockitoExtension.class)
class SysUserControllerTest {

    @Mock
    private SysUserService sysUserService;
    @InjectMocks
    private SysUserController controller;

    @Test
    void schoolExportWritesXlsxWithExpectedColumns() throws Exception {
        when(sysUserService.listSchoolAccountsForExport()).thenReturn(List.of(
                new SchoolAccountExportRowVO("贵阳市", "云岩区", "测试小学", "school001", "Aa123456")));
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.exportSchoolAccounts(response);

        assertTrue(response.getContentType().startsWith(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        assertTrue(response.getHeader("Content-disposition").contains(".xlsx"));
        byte[] content = response.getContentAsByteArray();
        assertEquals('P', content[0]);
        assertEquals('K', content[1]);

        List<SchoolAccountExportRowVO> rows = EasyExcel.read(new ByteArrayInputStream(content))
                .head(SchoolAccountExportRowVO.class)
                .sheet()
                .doReadSync();
        assertEquals(1, rows.size());
        assertEquals("测试小学", rows.getFirst().getSchool());
        assertEquals("school001", rows.getFirst().getUsername());
        assertEquals("Aa123456", rows.getFirst().getDefaultPassword());
    }
}

package com.guizhou.survey.auth.controller;

import com.alibaba.excel.EasyExcel;
import com.guizhou.survey.auth.api.vo.AreaAccountExportRowVO;
import com.guizhou.survey.auth.api.vo.SysUserImportOrgReferenceVO;
import com.guizhou.survey.auth.api.vo.SchoolAccountExportRowVO;
import com.guizhou.survey.auth.service.SysUserService;
import com.guizhou.survey.auth.support.SysUserImportExcelReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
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
    @Mock
    private SysUserImportExcelReader importExcelReader;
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


    @Test
    void importTemplateContainsFillReferenceAndInstructionSheets() throws Exception {
        when(sysUserService.listImportOrgReferences()).thenReturn(List.of(
                new SysUserImportOrgReferenceVO("学校管理员", "GY001", "测试小学",
                        "贵阳市", "云岩区", "测试小学")));
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.downloadImportTemplate(response);

        try (Workbook workbook = WorkbookFactory.create(
                new ByteArrayInputStream(response.getContentAsByteArray()))) {
            assertEquals(3, workbook.getNumberOfSheets());
            assertEquals("账号导入", workbook.getSheetName(0));
            assertEquals("机构编码参考", workbook.getSheetName(1));
            assertEquals("填写说明", workbook.getSheetName(2));
            assertEquals("管理员类型", workbook.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
            assertEquals("机构编码", workbook.getSheetAt(0).getRow(0).getCell(1).getStringCellValue());
            assertEquals("GY001", workbook.getSheetAt(1).getRow(1).getCell(1).getStringCellValue());
        }
    }

    @Test
    void cityAndCountyExportsWriteExpectedColumns() throws Exception {
        when(sysUserService.listCityAccountsForExport()).thenReturn(List.of(
                new AreaAccountExportRowVO("贵阳市", null, "贵阳市教育局", "city001",
                        "张主任", "市管理员", "Aa123456")));
        when(sysUserService.listCountyAccountsForExport()).thenReturn(List.of(
                new AreaAccountExportRowVO("贵阳市", "云岩区", "云岩区教育局", "county001",
                        "李主任", "区县管理员", "Aa123456")));

        MockHttpServletResponse cityResponse = new MockHttpServletResponse();
        controller.exportCityAccounts(cityResponse);
        MockHttpServletResponse countyResponse = new MockHttpServletResponse();
        controller.exportCountyAccounts(countyResponse);

        List<AreaAccountExportRowVO> cityRows = EasyExcel.read(
                        new ByteArrayInputStream(cityResponse.getContentAsByteArray()))
                .head(AreaAccountExportRowVO.class)
                .sheet()
                .doReadSync();
        List<AreaAccountExportRowVO> countyRows = EasyExcel.read(
                        new ByteArrayInputStream(countyResponse.getContentAsByteArray()))
                .head(AreaAccountExportRowVO.class)
                .sheet()
                .doReadSync();
        assertEquals("贵阳市教育局", cityRows.getFirst().getOrganization());
        assertEquals("张主任", cityRows.getFirst().getRealName());
        assertEquals("云岩区教育局", countyRows.getFirst().getOrganization());
        assertEquals("李主任", countyRows.getFirst().getRealName());
    }
}

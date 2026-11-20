package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.vo.SysUserImportOrgReferenceVO;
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
import static org.mockito.Mockito.when;

/** 后台管理员导入模板必须是可下载的真实 XLSX。 */
@ExtendWith(MockitoExtension.class)
class SysUserControllerTest {

    @Mock
    private SysUserService sysUserService;
    @Mock
    private SysUserImportExcelReader importExcelReader;
    @InjectMocks
    private SysUserController controller;

    @Test
    void importTemplateContainsFillReferenceAndInstructionSheets() throws Exception {
        when(sysUserService.listImportOrgReferences()).thenReturn(List.of(
                new SysUserImportOrgReferenceVO("学校管理员", "GY001", "测试小学",
                        "贵阳市", "云岩区", "测试小学")));
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.downloadImportTemplate(response);

        try (Workbook workbook = WorkbookFactory.create(
                new ByteArrayInputStream(response.getContentAsByteArray()))) {
            assertEquals(4, workbook.getNumberOfSheets());
            assertEquals("账号导入", workbook.getSheetName(0));
            assertEquals("填写示例", workbook.getSheetName(1));
            assertEquals("机构编码参考", workbook.getSheetName(2));
            assertEquals("填写说明", workbook.getSheetName(3));
            assertEquals("管理员类型", workbook.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
            assertEquals("市州名称", workbook.getSheetAt(0).getRow(0).getCell(1).getStringCellValue());
            assertEquals("市管理员", workbook.getSheetAt(1).getRow(1).getCell(0).getStringCellValue());
            assertEquals("区县管理员", workbook.getSheetAt(1).getRow(2).getCell(0).getStringCellValue());
            assertEquals("学校管理员", workbook.getSheetAt(1).getRow(3).getCell(0).getStringCellValue());
            assertEquals("GY001", workbook.getSheetAt(2).getRow(1).getCell(1).getStringCellValue());
        }
    }


}

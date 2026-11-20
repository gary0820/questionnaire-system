package com.guizhou.survey.auth;

import com.alibaba.excel.EasyExcel;
import com.guizhou.survey.auth.api.dto.SysUserImportRowDTO;
import com.guizhou.survey.auth.support.SysUserImportExcelReader;
import com.guizhou.survey.common.api.BizException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 后台管理员导入模板必须能按中文表头稳定读回。 */
class SysUserImportExcelReaderTest {

    private final SysUserImportExcelReader reader = new SysUserImportExcelReader();

    @Test
    void readsFirstSheetAndPreservesExcelLineNumbers() throws Exception {
        SysUserImportRowDTO city = row("市管理员", "CITY-01", "city_admin");
        SysUserImportRowDTO school = row("学校管理员", "SCHOOL-001", "school_admin");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        EasyExcel.write(output, SysUserImportRowDTO.class)
                .sheet("账号导入")
                .doWrite(List.of(city, school));

        MockMultipartFile file = new MockMultipartFile("file", "admins.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                output.toByteArray());

        List<SysUserImportRowDTO> rows = reader.read(file);

        assertEquals(2, rows.size());
        assertEquals(2, rows.get(0).getLineNo());
        assertEquals("市管理员", rows.get(0).getAdminType());
        assertEquals("CITY-01", rows.get(0).getOrgCode());
        assertEquals(3, rows.get(1).getLineNo());
        assertEquals("school_admin", rows.get(1).getUsername());
    }

    @Test
    void rejectsUnsupportedFileType() {
        MockMultipartFile file = new MockMultipartFile("file", "admins.csv",
                "text/csv", "adminType,orgCode".getBytes());
        assertThrows(BizException.class, () -> reader.read(file));
    }

    private SysUserImportRowDTO row(String adminType, String orgCode, String username) {
        SysUserImportRowDTO row = new SysUserImportRowDTO();
        row.setAdminType(adminType);
        row.setOrgCode(orgCode);
        row.setUsername(username);
        return row;
    }
}

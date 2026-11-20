package com.guizhou.survey.auth.support;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.guizhou.survey.auth.api.dto.SysUserImportRowDTO;
import com.guizhou.survey.common.api.BizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 后台管理员 Excel 读取；只读取第一张“账号导入”工作表。 */
@Slf4j
@Component
public class SysUserImportExcelReader {

    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final int MAX_ROWS = 5000;

    public List<SysUserImportRowDTO> read(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要导入的 Excel 文件");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BizException("导入文件不能超过 5 MB");
        }
        String filename = file.getOriginalFilename() == null
                ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (!filename.endsWith(".xlsx") && !filename.endsWith(".xls")) {
            throw new BizException("只支持 .xlsx 或 .xls 文件，请使用下载的导入模板");
        }

        List<SysUserImportRowDTO> rows = new ArrayList<>();
        try (InputStream input = file.getInputStream()) {
            EasyExcel.read(input, SysUserImportRowDTO.class,
                    new AnalysisEventListener<SysUserImportRowDTO>() {
                        @Override
                        public void invoke(SysUserImportRowDTO row, AnalysisContext context) {
                            if (row == null) {
                                return;
                            }
                            row.setLineNo(context.readRowHolder().getRowIndex() + 1);
                            rows.add(row);
                            if (rows.size() > MAX_ROWS) {
                                throw new BizException("单次最多导入 " + MAX_ROWS + " 行，请拆分文件");
                            }
                        }

                        @Override
                        public void doAfterAllAnalysed(AnalysisContext context) {
                            // 读取完成，无需额外处理。
                        }
                    }).sheet(0).doRead();
            return rows;
        } catch (BizException exception) {
            throw exception;
        } catch (Exception exception) {
            log.warn("[后台管理员导入] Excel 读取失败 filename={}", file.getOriginalFilename(), exception);
            throw new BizException("Excel 解析失败，请使用下载的模板并检查文件格式");
        }
    }
}

package com.guizhou.survey.exam.controller;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.web.GlobalExceptionHandler;
import com.guizhou.survey.exam.service.AdminAnswerExportTaskService;
import com.guizhou.survey.exam.service.AdminAnswerService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminAnswerDownloadControllerTest {
    @TempDir Path directory;

    @Test
    void headChecksTokenWithoutReadingTheFileAndGetStillDownloads() throws Exception {
        var tasks = mock(AdminAnswerExportTaskService.class);
        var controller = new AdminAnswerController(mock(AdminAnswerService.class), tasks);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new GlobalExceptionHandler()).build();
        Path file = directory.resolve("export.zip");
        byte[] zip = {80, 75, 5, 6};
        Files.write(file, zip);
        when(tasks.resolveDownload("valid")).thenReturn(new AdminAnswerExportTaskService.ExportDownload(file, "export.zip"));

        // HEAD 返回文件长度和下载头，但不返回文件内容。
        mvc.perform(head("/answer/export/download").param("token", "valid"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "application/zip"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, zip.length))
                .andExpect(content().bytes(new byte[0]));

        mvc.perform(get("/answer/export/download").param("token", "valid"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(zip));
        verify(tasks, times(2)).resolveDownload("valid");
    }

    @Test
    void expiredTokenHeadDoesNotReturnZipHeaders() throws Exception {
        var tasks = mock(AdminAnswerExportTaskService.class);
        when(tasks.resolveDownload("expired")).thenThrow(new BizException("下载票据已过期"));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminAnswerController(mock(AdminAnswerService.class), tasks))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(head("/answer/export/download").param("token", "expired"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"));
    }
}

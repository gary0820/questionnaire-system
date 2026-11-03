package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerExportRequestDTO;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedExportRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.mapper.UnsubmittedAnswerMapper;
import com.guizhou.survey.exam.mapper.model.SubmittedExportRow;
import com.guizhou.survey.exam.mapper.model.UnsubmittedExportRow;
import com.guizhou.survey.exam.service.AdminAnswerExportService;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport.UnsubmittedAssignment;
import com.guizhou.survey.exam.support.AnswerExportRowRenderer;
import com.guizhou.survey.exam.support.AnswerXlsxRenderer;
import com.guizhou.survey.exam.support.ProfileAnswerCountService;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 管理端大导出：ZIP 内每份问卷一个 XLSX，超过 Excel 单 Sheet 行数时自动拆分。
 */
@Service
public class AdminAnswerExportServiceImpl implements AdminAnswerExportService {
    private static final int ANSWER_BATCH_SIZE = 2_000;
    private static final int USER_BATCH_SIZE = 5_000;
    private static final int MAX_DATA_ROWS_PER_SHEET = 1_000_000;

    private final AnswerMapper answerMapper;
    private final UnsubmittedAnswerMapper unsubmittedAnswerMapper;
    private final AdminAnswerQuerySupport querySupport;
    private final ProfileAnswerCountService profileAnswerCountService;
    private final QuestionClient questionClient;
    private final AnswerExportRowRenderer rowRenderer;
    private final AnswerXlsxRenderer xlsxRenderer;
    private final TaskExecutor answerWorkbookExecutor;

    public AdminAnswerExportServiceImpl(
            AnswerMapper answerMapper,
            UnsubmittedAnswerMapper unsubmittedAnswerMapper,
            AdminAnswerQuerySupport querySupport,
            ProfileAnswerCountService profileAnswerCountService,
            QuestionClient questionClient,
            AnswerExportRowRenderer rowRenderer,
            AnswerXlsxRenderer xlsxRenderer,
            @Qualifier("answerWorkbookExecutor") TaskExecutor answerWorkbookExecutor) {
        this.answerMapper = answerMapper;
        this.unsubmittedAnswerMapper = unsubmittedAnswerMapper;
        this.querySupport = querySupport;
        this.profileAnswerCountService = profileAnswerCountService;
        this.questionClient = questionClient;
        this.rowRenderer = rowRenderer;
        this.xlsxRenderer = xlsxRenderer;
        this.answerWorkbookExecutor = answerWorkbookExecutor;
    }

    @Override
    public void exportSubmittedPackage(AnswerExportRequestDTO query, OutputStream outputStream,
                                       ExportProgress progress) throws IOException {
        requireAdmin();
        AnswerPageRequestDTO pageQuery = toPageQuery(query);
        boolean profileFilter = querySupport.hasProfileFilter(pageQuery);
        List<Integer> questionnaireIds = query.getQuestionnaireId() != null
                ? List.of(query.getQuestionnaireId())
                : profileFilter
                        ? submittedQuestionnaireIdsByProfile(pageQuery)
                        : submittedQuestionnaireIds(pageQuery);
        LocalDateTime cutoff = LocalDateTime.now();

        Map<Integer, Long> totalByQuestionnaire = countSubmittedByQuestionnaire(
                pageQuery, profileFilter, questionnaireIds, cutoff);
        long total = totalByQuestionnaire.values().stream().mapToLong(Long::longValue).sum();
        progress.update(0, total);
        AtomicLong processed = new AtomicLong();
        List<WorkbookSpec> specs = new ArrayList<>(questionnaireIds.size());
        Set<String> usedFileNames = xlsxRenderer.newSheetNameSet();
        for (Integer questionnaireId : questionnaireIds) {
            QuestionnairePaperDTO paper = questionClient.paper(questionnaireId).orThrow();
            AnswerExportRowRenderer.SubmittedLayout layout =
                    rowRenderer.buildSubmittedLayout(List.of(paper));
            specs.add(new WorkbookSpec(
                    xlsxRenderer.uniqueSheetName(paper.getName(), usedFileNames) + ".xlsx",
                    output -> writeSubmittedWorkbook(
                            output, pageQuery, questionnaireId,
                            paper, layout, cutoff, processed, total, progress)));
        }
        if (specs.isEmpty()) {
            specs.add(emptyWorkbookSpec("已答卷.xlsx", "没有符合条件的答卷"));
        }
        writeWorkbookPackage(outputStream, specs, processed, total, progress);
    }

    @Override
    public void exportUnsubmittedPackage(UnsubmittedExportRequestDTO query, OutputStream outputStream,
                                         ExportProgress progress) throws IOException {
        requireAdmin();
        UnsubmittedPageRequestDTO pageQuery = toUnsubmittedPageQuery(query);
        List<Integer> questionnaireIds = querySupport.questionnaireIds(pageQuery);
        Map<Integer, String> questionnaireNames = querySupport.questionnaireNames(questionnaireIds);
        AdminAnswerQuerySupport.UnsubmittedCountResult countResult =
                querySupport.countUnsubmitted(pageQuery);
        long total = countResult.total();
        progress.update(0, total);
        AtomicLong processed = new AtomicLong();
        List<WorkbookSpec> specs = new ArrayList<>(questionnaireIds.size());
        Set<String> usedFileNames = xlsxRenderer.newSheetNameSet();
        for (Integer questionnaireId : questionnaireIds) {
            String rawName = questionnaireNames.getOrDefault(
                    questionnaireId, "问卷 #" + questionnaireId);
            specs.add(new WorkbookSpec(
                    xlsxRenderer.uniqueSheetName(rawName, usedFileNames) + ".xlsx",
                    output -> writeUnsubmittedWorkbook(
                            output, pageQuery, questionnaireId, rawName, processed, total, progress)));
        }
        if (specs.isEmpty()) {
            specs.add(emptyWorkbookSpec("未答卷人员.xlsx", "没有未答卷人员"));
        }
        writeWorkbookPackage(outputStream, specs, processed, total, progress);
    }

    private void writeSubmittedWorkbook(
            OutputStream outputStream,
            AnswerPageRequestDTO query,
            Integer questionnaireId,
            QuestionnairePaperDTO paper,
            AnswerExportRowRenderer.SubmittedLayout layout,
            LocalDateTime cutoff,
            AtomicLong processed,
            long total,
            ExportProgress progress) throws IOException {
        try (SXSSFWorkbook workbook = xlsxRenderer.newWorkbook()) {
            Set<String> usedSheetNames = xlsxRenderer.newSheetNameSet();
            SheetSheetState state = new SheetSheetState();
            LocalDateTime afterTime = null;
            Long afterId = null;
            while (true) {
                final LocalDateTime boundaryTime = afterTime;
                final Long boundaryId = afterId;
                List<SubmittedExportRow> records = answerMapper.selectExportRowsAfter(
                        query.getUserId(), questionnaireId,
                        trim(query.getRealName()), trim(query.getSchoolName()),
                        trim(query.getCity()), trim(query.getCounty()),
                        cutoff, boundaryTime, boundaryId, ANSWER_BATCH_SIZE);
                if (records.isEmpty()) {
                    break;
                }
                for (SubmittedExportRow record : records) {
                    if (state.sheet == null || state.dataRows >= MAX_DATA_ROWS_PER_SHEET) {
                        if (state.sheet != null) {
                            xlsxRenderer.finish(
                                    state.sheet, state.rowIndex,
                                    7 + layout.questionHeaders().size());
                        }
                        state.sheet = xlsxRenderer.createSheet(
                                workbook, paper.getName(), layout, usedSheetNames);
                        state.rowIndex = 1;
                        state.dataRows = 0;
                    }
                    xlsxRenderer.writeRow(state.sheet, state.rowIndex++,
                            rowRenderer.submittedRowValues(
                                    record.toAnswer(), record.toUser(), paper, layout));
                    state.dataRows++;
                    processed.incrementAndGet();
                }
                SubmittedExportRow last = records.getLast();
                afterTime = last.getCreateTime();
                afterId = last.getId();
                if (records.size() < ANSWER_BATCH_SIZE) {
                    break;
                }
                progress.update(processed.get(), total);
            }
            if (state.sheet == null) {
                state.sheet = xlsxRenderer.createSheet(
                        workbook, paper.getName(), layout, usedSheetNames);
                state.rowIndex = 1;
            }
            xlsxRenderer.finish(
                    state.sheet, state.rowIndex,
                    7 + layout.questionHeaders().size());
            workbook.write(nonClosing(outputStream));
            progress.update(processed.get(), total);
        } finally {
            progress.update(processed.get(), total);
        }
    }

    private void writeUnsubmittedWorkbook(
            OutputStream outputStream,
            UnsubmittedPageRequestDTO baseQuery,
            Integer questionnaireId,
            String questionnaireName,
            AtomicLong processed,
            long total,
            ExportProgress progress) throws IOException {
        List<String> headers = List.of(
                "用户ID", "账号", "姓名", "学校", "市/州", "区县", "问卷ID", "问卷名称");
        int[] widths = {18, 18, 12, 28, 18, 14, 18, 24};
        try (SXSSFWorkbook workbook = xlsxRenderer.newWorkbook()) {
            Set<String> usedSheetNames = xlsxRenderer.newSheetNameSet();
            SheetSheetState state = new SheetSheetState();
            List<Integer> roleIds = unsubmittedAnswerMapper.selectRoleIds(questionnaireId);
            if (roleIds.size() == 1) {
                long afterId = 0L;
                while (true) {
                    List<UnsubmittedExportRow> rows =
                            unsubmittedAnswerMapper.selectExportRowsByRole(
                                    questionnaireId, roleIds.getFirst(),
                                    trim(baseQuery.getRealName()), trim(baseQuery.getCity()),
                                    trim(baseQuery.getCounty()), trim(baseQuery.getSchoolName()),
                                    afterId, USER_BATCH_SIZE);
                    if (rows.isEmpty()) {
                        break;
                    }
                    for (UnsubmittedExportRow row : rows) {
                        writeUnsubmittedRow(
                                workbook, questionnaireId, questionnaireName,
                                headers, widths, row, state, usedSheetNames);
                    }
                    processed.addAndGet(rows.size());
                    progress.update(processed.get(), total);
                    afterId = rows.getLast().getUserId();
                    if (rows.size() < USER_BATCH_SIZE) {
                        break;
                    }
                }
            } else {
                writeUnsubmittedFallback(
                        workbook, baseQuery, questionnaireId, questionnaireName,
                        headers, widths, state, usedSheetNames, processed, total, progress);
            }
            if (state.sheet == null) {
                state.sheet = xlsxRenderer.createSheet(
                        workbook, questionnaireName, headers, widths, usedSheetNames);
                state.rowIndex = 1;
            }
            xlsxRenderer.finish(state.sheet, state.rowIndex, 8);
            workbook.write(nonClosing(outputStream));
            progress.update(processed.get(), total);
        }
    }

    private void writeUnsubmittedRow(
            SXSSFWorkbook workbook,
            Integer questionnaireId,
            String questionnaireName,
            List<String> headers,
            int[] widths,
            UnsubmittedExportRow row,
            SheetSheetState state,
            Set<String> usedSheetNames) {
        if (state.sheet == null || state.dataRows >= MAX_DATA_ROWS_PER_SHEET) {
            if (state.sheet != null) {
                xlsxRenderer.finish(state.sheet, state.rowIndex, 8);
            }
            state.sheet = xlsxRenderer.createSheet(
                    workbook, questionnaireName, headers, widths, usedSheetNames);
            state.rowIndex = 1;
            state.dataRows = 0;
        }
        xlsxRenderer.writeRow(state.sheet, state.rowIndex++, List.of(
                row.getUserId(), row.getUsername(), row.getRealName(), row.getSchoolName(),
                row.getCity(), row.getCounty(), questionnaireId, questionnaireName));
        state.dataRows++;
    }

    private void writeUnsubmittedFallback(
            SXSSFWorkbook workbook,
            UnsubmittedPageRequestDTO baseQuery,
            Integer questionnaireId,
            String questionnaireName,
            List<String> headers,
            int[] widths,
            SheetSheetState state,
            Set<String> usedSheetNames,
            AtomicLong processed,
            long total,
            ExportProgress progress) {
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(questionnaireId));
        query.setRealName(baseQuery.getRealName());
        query.setCity(baseQuery.getCity());
        query.setCounty(baseQuery.getCounty());
        query.setSchoolName(baseQuery.getSchoolName());
        List<UnsubmittedAssignment> batch = new ArrayList<>(USER_BATCH_SIZE);
        querySupport.forEachUnsubmittedAssignment(query, assignment -> {
            batch.add(assignment);
            if (batch.size() >= USER_BATCH_SIZE) {
                flushUnsubmittedAssignments(
                        workbook, questionnaireId, questionnaireName, headers, widths,
                        batch, state, usedSheetNames);
                processed.addAndGet(batch.size());
                batch.clear();
                progress.update(processed.get(), total);
            }
        });
        if (!batch.isEmpty()) {
            flushUnsubmittedAssignments(
                    workbook, questionnaireId, questionnaireName, headers, widths,
                    batch, state, usedSheetNames);
            processed.addAndGet(batch.size());
        }
    }

    private void flushUnsubmittedAssignments(
            SXSSFWorkbook workbook,
            Integer questionnaireId,
            String questionnaireName,
            List<String> headers,
            int[] widths,
            List<UnsubmittedAssignment> batch,
            SheetSheetState state,
            Set<String> usedSheetNames) {
        Map<Long, UserBriefVO> users = querySupport.usersByIds(
                batch.stream().map(UnsubmittedAssignment::userId).distinct().toList());
        for (UnsubmittedAssignment assignment : batch) {
            UserBriefVO user = users.get(assignment.userId());
            UnsubmittedExportRow row = new UnsubmittedExportRow();
            row.setUserId(assignment.userId());
            if (user != null) {
                row.setUsername(user.getUsername());
                row.setRealName(user.getRealName());
                row.setSchoolName(user.getSchoolName());
                row.setCity(user.getCity());
                row.setCounty(user.getCounty());
            }
            writeUnsubmittedRow(
                    workbook, questionnaireId, questionnaireName,
                    headers, widths, row, state, usedSheetNames);
        }
    }

    private Map<Integer, Long> countSubmittedByQuestionnaire(
            AnswerPageRequestDTO query,
            boolean profileFilter,
            List<Integer> questionnaireIds,
            LocalDateTime cutoff) {
        List<CompletableFuture<Map.Entry<Integer, Long>>> futures = questionnaireIds.stream()
                .map(questionnaireId -> CompletableFuture.supplyAsync(
                        () -> Map.entry(questionnaireId, profileFilter
                                ? profileAnswerCountService.countBefore(
                                        query.getUserId(), questionnaireId,
                                        trim(query.getRealName()), trim(query.getSchoolName()),
                                        trim(query.getCity()), trim(query.getCounty()), cutoff)
                                : answerMapper.selectCount(submittedFilter(query)
                                        .eq(Answer::getQuestionnaireId, questionnaireId)
                                        .le(Answer::getCreateTime, cutoff))),
                        answerWorkbookExecutor))
                .toList();
        Map<Integer, Long> totals = new LinkedHashMap<>();
        futures.stream()
                .map(CompletableFuture::join)
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> totals.put(entry.getKey(), entry.getValue()));
        return totals;
    }

    private WorkbookSpec emptyWorkbookSpec(String fileName, String message) {
        return new WorkbookSpec(fileName, output -> {
            try (SXSSFWorkbook workbook = xlsxRenderer.newWorkbook()) {
                Sheet sheet = xlsxRenderer.createSheet(
                        workbook, "说明", List.of("说明"), new int[]{40},
                        xlsxRenderer.newSheetNameSet());
                xlsxRenderer.writeRow(sheet, 1, List.of(message));
                xlsxRenderer.finish(sheet, 2, 1);
                workbook.write(nonClosing(output));
            }
        });
    }

    /**
     * 先并行生成各问卷 XLSX 临时文件，再按顺序组装 ZIP。
     *
     * <p>XLSX 本身已经是压缩包，外层 ZIP 使用 STORED 并写入 CRC，避免再次 DEFLATE；
     * 任何工作簿失败都会等待其余任务结束后统一删除临时目录。
     */
    private void writeWorkbookPackage(
            OutputStream outputStream,
            List<WorkbookSpec> specs,
            AtomicLong processed,
            long total,
            ExportProgress progress) throws IOException {
        Path temporaryDirectory = Files.createTempDirectory("survey-export-workbooks-");
        try {
            List<CompletableFuture<GeneratedWorkbook>> futures = new ArrayList<>(specs.size());
            for (int index = 0; index < specs.size(); index++) {
                WorkbookSpec spec = specs.get(index);
                int fileIndex = index;
                futures.add(CompletableFuture.supplyAsync(() -> {
                    Path path = temporaryDirectory.resolve(fileIndex + "-" + spec.entryName());
                    try (OutputStream output = new BufferedOutputStream(Files.newOutputStream(path))) {
                        spec.writer().write(output);
                    } catch (Exception e) {
                        throw new CompletionException(e);
                    }
                    return new GeneratedWorkbook(spec.entryName(), path);
                }, answerWorkbookExecutor));
            }

            AtomicReference<Throwable> failure = new AtomicReference<>();
            List<GeneratedWorkbook> generated = new ArrayList<>(futures.size());
            for (CompletableFuture<GeneratedWorkbook> future : futures) {
                try {
                    generated.add(future.join());
                } catch (CompletionException e) {
                    failure.compareAndSet(null, e.getCause() == null ? e : e.getCause());
                }
            }
            if (failure.get() != null) {
                throw new IOException("生成 Excel 工作簿失败", failure.get());
            }

            try (ZipOutputStream zip = new ZipOutputStream(outputStream, StandardCharsets.UTF_8)) {
                for (GeneratedWorkbook workbook : generated) {
                    putStoredEntry(zip, workbook);
                }
            }
            progress.update(processed.get(), total);
        } finally {
            deleteTree(temporaryDirectory);
        }
    }

    private void putStoredEntry(ZipOutputStream zip, GeneratedWorkbook workbook) throws IOException {
        CRC32 crc = new CRC32();
        try (InputStream input = new BufferedInputStream(Files.newInputStream(workbook.path()))) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                crc.update(buffer, 0, read);
            }
        }
        ZipEntry entry = new ZipEntry(workbook.entryName());
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(Files.size(workbook.path()));
        entry.setCompressedSize(Files.size(workbook.path()));
        entry.setCrc(crc.getValue());
        zip.putNextEntry(entry);
        Files.copy(workbook.path(), zip);
        zip.closeEntry();
    }

    private void deleteTree(Path root) {
        if (!Files.exists(root)) {
            return;
        }
        try (var paths = Files.walk(root)) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // 临时文件清理失败不覆盖原始导出异常。
                }
            });
        } catch (IOException ignored) {
            // 同上：清理失败由操作系统临时目录定时回收。
        }
    }

    private LambdaQueryWrapper<Answer> submittedFilter(
            AnswerPageRequestDTO query) {
        return new LambdaQueryWrapper<Answer>()
                .eq(query.getUserId() != null, Answer::getUserId, query.getUserId());
    }

    private List<Integer> submittedQuestionnaireIds(
            AnswerPageRequestDTO query) {
        return answerMapper.selectList(submittedFilter(query)
                        .select(Answer::getQuestionnaireId)
                        .groupBy(Answer::getQuestionnaireId))
                .stream().map(Answer::getQuestionnaireId).distinct().sorted().toList();
    }

    private List<Integer> submittedQuestionnaireIdsByProfile(AnswerPageRequestDTO query) {
        return answerMapper.selectQuestionnaireIdsByProfile(
                query.getUserId(), trim(query.getRealName()), trim(query.getSchoolName()),
                trim(query.getCity()), trim(query.getCounty()));
    }

    private String trim(String value) {
        return StringUtils.trimWhitespace(value);
    }

    private AnswerPageRequestDTO toPageQuery(AnswerExportRequestDTO query) {
        AnswerPageRequestDTO pageQuery = new AnswerPageRequestDTO();
        pageQuery.setUserId(query.getUserId());
        pageQuery.setQuestionnaireId(query.getQuestionnaireId());
        pageQuery.setRealName(query.getRealName());
        pageQuery.setSchoolName(query.getSchoolName());
        pageQuery.setCity(query.getCity());
        pageQuery.setCounty(query.getCounty());
        return pageQuery;
    }

    private UnsubmittedPageRequestDTO toUnsubmittedPageQuery(UnsubmittedExportRequestDTO query) {
        UnsubmittedPageRequestDTO pageQuery = new UnsubmittedPageRequestDTO();
        pageQuery.setQuestionnaireId(query.getQuestionnaireId());
        pageQuery.setQuestionnaireIds(query.getQuestionnaireIds());
        pageQuery.setCity(query.getCity());
        pageQuery.setCounty(query.getCounty());
        pageQuery.setRealName(query.getRealName());
        pageQuery.setSchoolName(query.getSchoolName());
        return pageQuery;
    }

    private OutputStream nonClosing(OutputStream outputStream) {
        return new FilterOutputStream(outputStream) {
            @Override
            public void close() throws IOException {
                flush();
            }
        };
    }

    private void requireAdmin() {
        LoginUser user = UserContext.require();
        if (!Roles.ADMIN.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可导出答卷数据");
        }
    }

    private static final class SheetSheetState {
        private Sheet sheet;
        private int rowIndex;
        private int dataRows;
    }

    @FunctionalInterface
    private interface WorkbookWriter {
        void write(OutputStream output) throws Exception;
    }

    private record WorkbookSpec(String entryName, WorkbookWriter writer) {
    }

    private record GeneratedWorkbook(String entryName, Path path) {
    }
}

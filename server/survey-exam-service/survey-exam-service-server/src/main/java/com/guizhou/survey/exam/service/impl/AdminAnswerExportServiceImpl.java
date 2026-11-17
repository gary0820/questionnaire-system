package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.auth.api.vo.UserSchoolIdVO;
import com.guizhou.survey.auth.api.client.AuthSchoolIdClient;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.PermissionCodes;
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

import java.io.BufferedOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.CRC32;
import java.util.zip.CheckedOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 管理端大导出：ZIP 内每份问卷一个 XLSX，超过 Excel 单 Sheet 行数时自动拆分。
 */
@Service
public class AdminAnswerExportServiceImpl implements AdminAnswerExportService {
    /**
     * 已答卷导出优先使用较大的键集批次。
     *
     * <p>单批只保留 1 万行，单卷仍可控制在数十 MB 内；相比 2000 行一批，
     * 全量 5000 万行可少执行约 2 万次 SQL，同时不改变排序和断点语义。
     */
    private static final int ANSWER_BATCH_SIZE = 10_000;
    private static final int USER_BATCH_SIZE = 5_000;
    private static final int EXPORT_USER_QUERY_BATCH_SIZE = 1_000;
    private static final int MAX_DATA_ROWS_PER_SHEET = 1_000_000;

    private final AnswerMapper answerMapper;
    private final UnsubmittedAnswerMapper unsubmittedAnswerMapper;
    private final AdminAnswerQuerySupport querySupport;
    private final ProfileAnswerCountService profileAnswerCountService;
    private final QuestionClient questionClient;
    private final AuthSchoolIdClient schoolIdClient;
    private final AnswerExportRowRenderer rowRenderer;
    private final AnswerXlsxRenderer xlsxRenderer;
    private final TaskExecutor answerWorkbookExecutor;
    private final TaskExecutor submittedExportUserExecutor;

    public AdminAnswerExportServiceImpl(
            AnswerMapper answerMapper,
            UnsubmittedAnswerMapper unsubmittedAnswerMapper,
            AdminAnswerQuerySupport querySupport,
            ProfileAnswerCountService profileAnswerCountService,
            QuestionClient questionClient,
            AuthSchoolIdClient schoolIdClient,
            AnswerExportRowRenderer rowRenderer,
            AnswerXlsxRenderer xlsxRenderer,
            @Qualifier("answerWorkbookExecutor") TaskExecutor answerWorkbookExecutor,
            @Qualifier("submittedExportUserExecutor") TaskExecutor submittedExportUserExecutor) {
        this.answerMapper = answerMapper;
        this.unsubmittedAnswerMapper = unsubmittedAnswerMapper;
        this.querySupport = querySupport;
        this.profileAnswerCountService = profileAnswerCountService;
        this.questionClient = questionClient;
        this.schoolIdClient = schoolIdClient;
        this.rowRenderer = rowRenderer;
        this.xlsxRenderer = xlsxRenderer;
        this.answerWorkbookExecutor = answerWorkbookExecutor;
        this.submittedExportUserExecutor = submittedExportUserExecutor;
    }

    @Override
    public void exportSubmittedPackage(AnswerExportRequestDTO query, OutputStream outputStream,
                                       ExportProgress progress) throws IOException {
        requireExport(PermissionCodes.ANSWER_EXPORT);
        AnswerPageRequestDTO pageQuery = toPageQuery(query);
        boolean includeDuplicates = Boolean.TRUE.equals(query.getIncludeDuplicateRecords());
        List<SchoolScopeVO> scopes = querySupport.scopeSchools();
        boolean profileFilter = querySupport.hasProfileFilter(pageQuery) || scopes != null;
        List<Integer> questionnaireIds = query.getQuestionnaireId() != null
                ? List.of(query.getQuestionnaireId())
                : profileFilter
                        ? submittedQuestionnaireIdsByProfile(pageQuery, scopes)
                        : submittedQuestionnaireIds(pageQuery);
        LocalDateTime cutoff = LocalDateTime.now();

        Map<Integer, Long> totalByQuestionnaire = countSubmittedByQuestionnaire(
                pageQuery, profileFilter, includeDuplicates, scopes, questionnaireIds, cutoff);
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
                            output, pageQuery, questionnaireId, profileFilter, includeDuplicates, scopes,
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
        requireExport(PermissionCodes.ANSWER_UNSUBMITTED_EXPORT);
        UnsubmittedPageRequestDTO pageQuery = toUnsubmittedPageQuery(query);
        List<SchoolScopeVO> scopes = querySupport.scopeSchools();
        List<Integer> questionnaireIds = querySupport.questionnaireIds(pageQuery, scopes);
        Map<Integer, String> questionnaireNames = querySupport.questionnaireNames(questionnaireIds);
        AdminAnswerQuerySupport.UnsubmittedCountResult countResult =
                querySupport.countUnsubmitted(pageQuery, scopes);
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
                            output, pageQuery, scopes, questionnaireId, rawName,
                            processed, total, progress)));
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
            boolean profileFilter,
            boolean includeDuplicates,
            List<SchoolScopeVO> scopes,
            QuestionnairePaperDTO paper,
            AnswerExportRowRenderer.SubmittedLayout layout,
            LocalDateTime cutoff,
            AtomicLong processed,
            long total,
            ExportProgress progress) throws IOException {
        try (SXSSFWorkbook workbook = xlsxRenderer.newWorkbook()) {
            Set<String> usedSheetNames = xlsxRenderer.newSheetNameSet();
            AnswerExportRowRenderer.SubmittedRowValueResolver rowValueResolver =
                    rowRenderer.submittedRowValueResolver(paper, layout);
            int[] columnWidths = xlsxRenderer.submittedColumnWidths(layout);
            SheetSheetState state = new SheetSheetState();
            LocalDateTime afterTime = null;
            Long afterId = null;
            while (true) {
                final LocalDateTime boundaryTime = afterTime;
                final Long boundaryId = afterId;
                List<Answer> answers;
                Map<Long, UserBriefVO> users;
                if (profileFilter) {
                    if (includeDuplicates) {
                        answers = answerMapper.selectByProfileDescendingAfter(
                                query.getUserId(), questionnaireId,
                                trim(query.getRealName()), trim(query.getSchoolName()),
                                trim(query.getCity()), trim(query.getCounty()),
                                scopes, cutoff, boundaryTime, boundaryId, ANSWER_BATCH_SIZE);
                        users = loadSubmittedExportUsers(answers);
                    } else {
                        List<SubmittedExportRow> records = answerMapper.selectExportRowsAfter(
                                query.getUserId(), questionnaireId,
                                trim(query.getRealName()), trim(query.getSchoolName()),
                                trim(query.getCity()), trim(query.getCounty()),
                                scopes, cutoff, boundaryTime, boundaryId, ANSWER_BATCH_SIZE);
                        answers = records.stream().map(SubmittedExportRow::toAnswer).toList();
                        users = records.stream().collect(java.util.stream.Collectors.toMap(
                                SubmittedExportRow::getUserId,
                                SubmittedExportRow::toUser,
                                (left, right) -> left));
                    }
                } else {
                    answers = includeDuplicates
                            ? answerMapper.selectAllExportAnswersAfter(
                                    query.getUserId(), questionnaireId, cutoff,
                                    boundaryTime, boundaryId, ANSWER_BATCH_SIZE)
                            : answerMapper.selectExportAnswersAfter(
                                    query.getUserId(), questionnaireId, cutoff,
                                    boundaryTime, boundaryId, ANSWER_BATCH_SIZE);
                    users = loadSubmittedExportUsers(answers);
                }
                if (answers.isEmpty()) {
                    break;
                }
                Map<Long, String> schoolIds = loadSubmittedSchoolIds(answers);
                for (Answer answer : answers) {
                    if (state.sheet == null || state.dataRows >= MAX_DATA_ROWS_PER_SHEET) {
                        if (state.sheet != null) {
                            xlsxRenderer.finishSubmitted(state.sheet, state.rowIndex, state.columnWidths);
                        }
                        state.sheet = xlsxRenderer.createSheet(
                                workbook, paper.getName(), layout, usedSheetNames);
                        state.columnWidths = columnWidths;
                        state.rowIndex = 2;
                        state.dataRows = 0;
                    }
                    xlsxRenderer.writeSubmittedRow(state.sheet, state.rowIndex++,
                            rowValueResolver.resolve(answer, users.get(answer.getUserId()),
                                    schoolIds.get(answer.getUserId())), layout);
                    state.dataRows++;
                    processed.incrementAndGet();
                }
                Answer last = answers.getLast();
                afterTime = last.getCreateTime();
                afterId = last.getId();
                if (answers.size() < ANSWER_BATCH_SIZE) {
                    break;
                }
                progress.update(processed.get(), total);
            }
            if (state.sheet == null) {
                state.sheet = xlsxRenderer.createSheet(
                        workbook, paper.getName(), layout, usedSheetNames);
                state.columnWidths = columnWidths;
                state.rowIndex = 2;
            }
            xlsxRenderer.finishSubmitted(state.sheet, state.rowIndex, state.columnWidths);
            workbook.write(nonClosing(outputStream));
            progress.update(processed.get(), total);
        } finally {
            progress.update(processed.get(), total);
        }
    }

    /**
     * 按主键批量补名单资料。
     *
     * <p>无资料筛选时，答案查询不再在 MySQL 内逐行回表；这里把最多 1 万个用户
     * 拆成 1000 个一组并行读取，再由调用方按原答卷顺序组装。1000 是 MySQL
     * IN 查询的可控上限，查询数固定且线程池有界。
     */
    private Map<Long, UserBriefVO> loadSubmittedExportUsers(List<Answer> answers) {
        List<Long> userIds = answers.stream()
                .map(Answer::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (userIds.isEmpty()) {
            return Map.of();
        }

        List<CompletableFuture<List<UserBriefVO>>> futures = new ArrayList<>(
                (userIds.size() + EXPORT_USER_QUERY_BATCH_SIZE - 1) / EXPORT_USER_QUERY_BATCH_SIZE);
        for (int from = 0; from < userIds.size(); from += EXPORT_USER_QUERY_BATCH_SIZE) {
            List<Long> batch = userIds.subList(
                    from, Math.min(from + EXPORT_USER_QUERY_BATCH_SIZE, userIds.size()));
            futures.add(CompletableFuture.supplyAsync(
                    () -> answerMapper.selectExportUsersByIds(batch),
                    submittedExportUserExecutor));
        }

        Map<Long, UserBriefVO> users = new HashMap<>(userIds.size());
        for (CompletableFuture<List<UserBriefVO>> future : futures) {
            for (UserBriefVO user : future.join()) {
                users.putIfAbsent(user.getId(), user);
            }
        }
        return users;
    }

    /** 分批向名单所属服务读取学校编码，并在并行查询中传递导出管理员身份。 */
    private Map<Long, String> loadSubmittedSchoolIds(List<Answer> answers) {
        List<Long> userIds = answers.stream().map(Answer::getUserId).filter(Objects::nonNull).distinct().toList();
        LoginUser actor = UserContext.require();
        List<CompletableFuture<List<UserSchoolIdVO>>> futures = new ArrayList<>();
        for (int from = 0; from < userIds.size(); from += EXPORT_USER_QUERY_BATCH_SIZE) {
            List<Long> batch = userIds.subList(from, Math.min(from + EXPORT_USER_QUERY_BATCH_SIZE, userIds.size()));
            futures.add(CompletableFuture.supplyAsync(() -> {
                LoginUser previous = UserContext.get();
                try {
                    UserContext.set(actor);
                    return schoolIdClient.schoolIds(batch).orThrow();
                } finally {
                    if (previous == null) { UserContext.clear(); }
                    else { UserContext.set(previous); }
                }
            }, submittedExportUserExecutor));
        }
        Map<Long, String> schoolIds = new HashMap<>(userIds.size());
        for (CompletableFuture<List<UserSchoolIdVO>> future : futures) {
            for (UserSchoolIdVO item : future.join()) {
                if (item.getSchoolId() != null) {
                    schoolIds.put(item.getUserId(), item.getSchoolId());
                }
            }
        }
        return schoolIds;
    }

    private void writeUnsubmittedWorkbook(
            OutputStream outputStream,
            UnsubmittedPageRequestDTO baseQuery,
            List<SchoolScopeVO> scopes,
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
                                    scopes,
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
                writeUnsubmittedRows(
                        workbook, baseQuery, scopes, questionnaireId, questionnaireName,
                        headers, widths, state, usedSheetNames, processed, total, progress);
            }
            if (state.sheet == null) {
                state.sheet = xlsxRenderer.createSheet(
                        workbook, questionnaireName, headers, widths, usedSheetNames);
                state.columnWidths = widths;
                state.rowIndex = 1;
            }
            xlsxRenderer.finish(state.sheet, state.rowIndex, state.columnWidths);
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
                xlsxRenderer.finish(state.sheet, state.rowIndex, state.columnWidths);
            }
            state.sheet = xlsxRenderer.createSheet(
                    workbook, questionnaireName, headers, widths, usedSheetNames);
            state.columnWidths = widths;
            state.rowIndex = 1;
            state.dataRows = 0;
        }
        xlsxRenderer.writeRow(state.sheet, state.rowIndex++, Arrays.<Object>asList(
                row.getUserId(), row.getUsername(), row.getRealName(), row.getSchoolName(),
                row.getCity(), row.getCounty(), questionnaireId, questionnaireName));
        state.dataRows++;
    }

    private void writeUnsubmittedRows(
            SXSSFWorkbook workbook,
            UnsubmittedPageRequestDTO baseQuery,
            List<SchoolScopeVO> scopes,
            Integer questionnaireId,
            String questionnaireName,
            List<String> headers,
            int[] widths,
            SheetSheetState state,
            Set<String> usedSheetNames,
            AtomicLong processed,
            long total,
            ExportProgress progress) {
        long afterId = 0L;
        while (true) {
            List<UnsubmittedExportRow> rows = unsubmittedAnswerMapper.selectExportRows(
                    questionnaireId, scopes,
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
    }

    private Map<Integer, Long> countSubmittedByQuestionnaire(
            AnswerPageRequestDTO query,
            boolean profileFilter,
            boolean includeDuplicates,
            List<SchoolScopeVO> scopes,
            List<Integer> questionnaireIds,
            LocalDateTime cutoff) {
        List<CompletableFuture<Map.Entry<Integer, Long>>> futures = questionnaireIds.stream()
                .map(questionnaireId -> CompletableFuture.supplyAsync(
                        () -> Map.entry(questionnaireId, countSubmittedForQuestionnaire(
                                query, questionnaireId, profileFilter, includeDuplicates, scopes, cutoff)),
                        answerWorkbookExecutor))
                .toList();
        Map<Integer, Long> totals = new LinkedHashMap<>();
        futures.stream()
                .map(CompletableFuture::join)
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> totals.put(entry.getKey(), entry.getValue()));
        return totals;
    }

    private long countSubmittedForQuestionnaire(
            AnswerPageRequestDTO query,
            Integer questionnaireId,
            boolean profileFilter,
            boolean includeDuplicates,
            List<SchoolScopeVO> scopes,
            LocalDateTime cutoff) {
        if (profileFilter) {
            return includeDuplicates
                    ? profileAnswerCountService.countRowsBefore(
                            query.getUserId(), questionnaireId,
                            trim(query.getRealName()), trim(query.getSchoolName()),
                            trim(query.getCity()), trim(query.getCounty()), cutoff, scopes)
                    : profileAnswerCountService.countBefore(
                            query.getUserId(), questionnaireId,
                            trim(query.getRealName()), trim(query.getSchoolName()),
                            trim(query.getCity()), trim(query.getCounty()), cutoff, scopes);
        }
        return includeDuplicates
                ? answerMapper.countByQuestionnaireBefore(query.getUserId(), questionnaireId, cutoff)
                : answerMapper.countLatestByQuestionnaire(query.getUserId(), questionnaireId, cutoff);
    }

    private WorkbookSpec emptyWorkbookSpec(String fileName, String message) {
        return new WorkbookSpec(fileName, output -> {
            try (SXSSFWorkbook workbook = xlsxRenderer.newWorkbook()) {
                Sheet sheet = xlsxRenderer.createSheet(
                        workbook, "说明", List.of("说明"), new int[]{40},
                        xlsxRenderer.newSheetNameSet());
                xlsxRenderer.writeRow(sheet, 1, List.of(message));
                xlsxRenderer.finish(sheet, 2, new int[]{40});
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
            LoginUser actor = UserContext.require();
            List<CompletableFuture<GeneratedWorkbook>> futures = new ArrayList<>(specs.size());
            for (int index = 0; index < specs.size(); index++) {
                WorkbookSpec spec = specs.get(index);
                int fileIndex = index;
                futures.add(CompletableFuture.supplyAsync(() -> {
                    LoginUser previous = UserContext.get();
                    UserContext.set(actor);
                    // 临时文件名只使用 ASCII；SAE 容器文件系统编码不保证是 UTF-8。
                    Path path = temporaryDirectory.resolve(fileIndex + ".xlsx");
                    CRC32 crc = new CRC32();
                    try (CheckedOutputStream output = new CheckedOutputStream(
                            new BufferedOutputStream(Files.newOutputStream(path)), crc)) {
                        spec.writer().write(output);
                    } catch (Exception e) {
                        throw new CompletionException(e);
                    } finally {
                        if (previous == null) { UserContext.clear(); }
                        else { UserContext.set(previous); }
                    }
                    return new GeneratedWorkbook(spec.entryName(), path, crc.getValue());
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
        ZipEntry entry = new ZipEntry(workbook.entryName());
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(Files.size(workbook.path()));
        entry.setCompressedSize(Files.size(workbook.path()));
        entry.setCrc(workbook.crc());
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

    private List<Integer> submittedQuestionnaireIdsByProfile(
            AnswerPageRequestDTO query, List<SchoolScopeVO> scopes) {
        return answerMapper.selectQuestionnaireIdsByProfile(
                query.getUserId(), trim(query.getRealName()), trim(query.getSchoolName()),
                trim(query.getCity()), trim(query.getCounty()), scopes);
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

    private void requireExport(String permission) {
        LoginUser user = UserContext.require();
        if (!PermissionChecker.has(user, permission)) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可导出答卷数据");
        }
    }

    private static final class SheetSheetState {
        private Sheet sheet;
        private int[] columnWidths;
        private int rowIndex;
        private int dataRows;
    }

    @FunctionalInterface
    private interface WorkbookWriter {
        void write(OutputStream output) throws Exception;
    }

    private record WorkbookSpec(String entryName, WorkbookWriter writer) {
    }

    private record GeneratedWorkbook(String entryName, Path path, long crc) {
    }
}

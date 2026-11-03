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
import com.guizhou.survey.exam.service.AdminAnswerExportService;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport.UnsubmittedAssignment;
import com.guizhou.survey.exam.support.AnswerExportRowRenderer;
import com.guizhou.survey.exam.support.AnswerXlsxRenderer;
import com.guizhou.survey.exam.support.ProfileAnswerCountService;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 管理端大导出：ZIP 内每份问卷一个 XLSX，超过 Excel 单 Sheet 行数时自动拆分。
 */
@Service
@RequiredArgsConstructor
public class AdminAnswerExportServiceImpl implements AdminAnswerExportService {
    private static final int ANSWER_BATCH_SIZE = 500;
    private static final int USER_BATCH_SIZE = 1000;
    private static final int MAX_DATA_ROWS_PER_SHEET = 1_000_000;

    private final AnswerMapper answerMapper;
    private final AdminAnswerQuerySupport querySupport;
    private final ProfileAnswerCountService profileAnswerCountService;
    private final QuestionClient questionClient;
    private final AnswerExportRowRenderer rowRenderer;
    private final AnswerXlsxRenderer xlsxRenderer;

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

        Map<Integer, Long> totalByQuestionnaire = new LinkedHashMap<>();
        for (Integer questionnaireId : questionnaireIds) {
            totalByQuestionnaire.put(questionnaireId,
                    profileFilter
                            ? profileAnswerCountService.countBefore(
                                    pageQuery.getUserId(), questionnaireId,
                                    trim(pageQuery.getRealName()), trim(pageQuery.getSchoolName()),
                                    trim(pageQuery.getCity()), trim(pageQuery.getCounty()), cutoff)
                            : answerMapper.selectCount(submittedFilter(pageQuery)
                                    .eq(Answer::getQuestionnaireId, questionnaireId)
                                    .le(Answer::getCreateTime, cutoff)));
        }
        long total = totalByQuestionnaire.values().stream().mapToLong(Long::longValue).sum();

        try (ZipOutputStream zip = new ZipOutputStream(outputStream, StandardCharsets.UTF_8)) {
            if (questionnaireIds.isEmpty()) {
                writeEmptyWorkbook(zip, "已答卷.xlsx");
                progress.update(0, 0);
                return;
            }
            Set<String> usedFileNames = xlsxRenderer.newSheetNameSet();
            long[] processed = {0};
            for (Integer questionnaireId : questionnaireIds) {
                QuestionnairePaperDTO paper = questionClient.paper(questionnaireId).orThrow();
                AnswerExportRowRenderer.SubmittedLayout layout =
                        rowRenderer.buildSubmittedLayout(List.of(paper));
                String fileName = xlsxRenderer.uniqueSheetName(paper.getName(), usedFileNames) + ".xlsx";
                zip.putNextEntry(new ZipEntry(fileName));
                writeSubmittedWorkbook(zip, pageQuery, profileFilter, questionnaireId,
                        paper, layout, cutoff, processed, total, progress);
                zip.closeEntry();
            }
        }
    }

    @Override
    public void exportUnsubmittedPackage(UnsubmittedExportRequestDTO query, OutputStream outputStream,
                                         ExportProgress progress) throws IOException {
        requireAdmin();
        UnsubmittedPageRequestDTO pageQuery = toUnsubmittedPageQuery(query);
        List<Integer> questionnaireIds = querySupport.questionnaireIds(pageQuery);
        Map<Integer, String> questionnaireNames = querySupport.questionnaireNames(questionnaireIds);
        try (ZipOutputStream zip = new ZipOutputStream(outputStream, StandardCharsets.UTF_8)) {
            Set<String> usedFileNames = xlsxRenderer.newSheetNameSet();
            long[] processed = {0};
            for (Integer questionnaireId : questionnaireIds) {
                String rawName = questionnaireNames.getOrDefault(
                        questionnaireId, "问卷 #" + questionnaireId);
                String fileName = xlsxRenderer.uniqueSheetName(rawName, usedFileNames) + ".xlsx";
                zip.putNextEntry(new ZipEntry(fileName));
                writeUnsubmittedWorkbook(zip, pageQuery, questionnaireId, rawName,
                        questionnaireNames, processed, progress);
                zip.closeEntry();
            }
        }
    }

    private void writeSubmittedWorkbook(
            OutputStream outputStream,
            AnswerPageRequestDTO query,
            boolean profileFilter,
            Integer questionnaireId,
            QuestionnairePaperDTO paper,
            AnswerExportRowRenderer.SubmittedLayout layout,
            LocalDateTime cutoff,
            long[] processed,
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
                List<Answer> records = profileFilter
                        ? answerMapper.selectByProfileDescendingAfter(
                                query.getUserId(), questionnaireId,
                                trim(query.getRealName()), trim(query.getSchoolName()),
                                trim(query.getCity()), trim(query.getCounty()),
                                cutoff, boundaryTime, boundaryId, ANSWER_BATCH_SIZE)
                        : answerMapper.selectList(submittedFilter(query)
                                .select(Answer::getId, Answer::getUserId, Answer::getQuestionnaireId,
                                        Answer::getAnswers, Answer::getCreateTime)
                                .eq(Answer::getQuestionnaireId, questionnaireId)
                                .le(Answer::getCreateTime, cutoff)
                                .and(boundaryTime != null, condition -> condition
                                        .lt(Answer::getCreateTime, boundaryTime)
                                        .or(tie -> tie.eq(Answer::getCreateTime, boundaryTime)
                                                .lt(Answer::getId, boundaryId)))
                                .orderByDesc(Answer::getCreateTime, Answer::getId)
                                .last("LIMIT " + ANSWER_BATCH_SIZE));
                if (records.isEmpty()) {
                    break;
                }
                Map<Long, UserBriefVO> users = querySupport.usersByIds(
                        records.stream().map(Answer::getUserId).distinct().toList());
                for (Answer answer : records) {
                    if (state.sheet == null || state.dataRows >= MAX_DATA_ROWS_PER_SHEET) {
                        if (state.sheet != null) {
                            xlsxRenderer.finish(state.sheet, state.rowIndex);
                        }
                        state.sheet = xlsxRenderer.createSheet(
                                workbook, paper.getName(), layout, usedSheetNames);
                        state.rowIndex = 1;
                        state.dataRows = 0;
                    }
                    xlsxRenderer.writeRow(state.sheet, state.rowIndex++,
                            rowRenderer.submittedRowValues(
                                    answer, users.get(answer.getUserId()), paper, layout));
                    state.dataRows++;
                    processed[0]++;
                }
                Answer last = records.getLast();
                afterTime = last.getCreateTime();
                afterId = last.getId();
                if (records.size() < ANSWER_BATCH_SIZE) {
                    break;
                }
                progress.update(processed[0], total);
            }
            if (state.sheet == null) {
                state.sheet = xlsxRenderer.createSheet(
                        workbook, paper.getName(), layout, usedSheetNames);
                state.rowIndex = 1;
            }
            xlsxRenderer.finish(state.sheet, state.rowIndex);
            workbook.write(nonClosing(outputStream));
            progress.update(processed[0], total);
        } finally {
            progress.update(processed[0], total);
        }
    }

    private void writeUnsubmittedWorkbook(
            OutputStream outputStream,
            UnsubmittedPageRequestDTO baseQuery,
            Integer questionnaireId,
            String questionnaireName,
            Map<Integer, String> questionnaireNames,
            long[] processed,
            ExportProgress progress) throws IOException {
        List<String> headers = List.of(
                "用户ID", "账号", "姓名", "学校", "市/州", "区县", "问卷ID", "问卷名称");
        int[] widths = {18, 18, 12, 28, 18, 14, 18, 24};
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(questionnaireId));
        query.setCity(baseQuery.getCity());
        query.setCounty(baseQuery.getCounty());
        query.setRealName(baseQuery.getRealName());
        query.setSchoolName(baseQuery.getSchoolName());

        try (SXSSFWorkbook workbook = xlsxRenderer.newWorkbook()) {
            Set<String> usedSheetNames = xlsxRenderer.newSheetNameSet();
            SheetSheetState state = new SheetSheetState();
            List<UnsubmittedAssignment> batch = new ArrayList<>(USER_BATCH_SIZE);
            querySupport.forEachUnsubmittedAssignment(query, assignment -> {
                batch.add(assignment);
                if (batch.size() >= USER_BATCH_SIZE) {
                    writeUnsubmittedBatch(workbook, questionnaireName, headers, widths,
                            questionnaireNames, batch, state, usedSheetNames);
                    processed[0] += batch.size();
                    batch.clear();
                    progress.update(processed[0], -1);
                }
            });
            if (!batch.isEmpty()) {
                writeUnsubmittedBatch(workbook, questionnaireName, headers, widths,
                        questionnaireNames, batch, state, usedSheetNames);
                processed[0] += batch.size();
            }
            if (state.sheet == null) {
                state.sheet = xlsxRenderer.createSheet(
                        workbook, questionnaireName, headers, widths, usedSheetNames);
                state.rowIndex = 1;
            }
            xlsxRenderer.finish(state.sheet, state.rowIndex);
            workbook.write(nonClosing(outputStream));
            progress.update(processed[0], -1);
        }
    }

    private void writeUnsubmittedBatch(
            SXSSFWorkbook workbook,
            String questionnaireName,
            List<String> headers,
            int[] widths,
            Map<Integer, String> questionnaireNames,
            List<UnsubmittedAssignment> batch,
            SheetSheetState state,
            Set<String> usedSheetNames) {
        Map<Long, UserBriefVO> users = querySupport.usersByIds(
                batch.stream().map(UnsubmittedAssignment::userId).distinct().toList());
        for (UnsubmittedAssignment assignment : batch) {
            if (state.sheet == null || state.dataRows >= MAX_DATA_ROWS_PER_SHEET) {
                if (state.sheet != null) {
                    xlsxRenderer.finish(state.sheet, state.rowIndex);
                }
                state.sheet = xlsxRenderer.createSheet(
                        workbook, questionnaireName, headers, widths, usedSheetNames);
                state.rowIndex = 1;
                state.dataRows = 0;
            }
            UserBriefVO user = users.get(assignment.userId());
            List<Object> values = new ArrayList<>(8);
            values.add(assignment.userId());
            values.add(user == null ? null : user.getUsername());
            values.add(user == null ? null : user.getRealName());
            values.add(user == null ? null : user.getSchoolName());
            values.add(user == null ? null : user.getCity());
            values.add(user == null ? null : user.getCounty());
            values.add(assignment.questionnaireId());
            values.add(questionnaireNames.getOrDefault(
                    assignment.questionnaireId(), "问卷 #" + assignment.questionnaireId()));
            xlsxRenderer.writeRow(state.sheet, state.rowIndex++, values);
            state.dataRows++;
        }
    }

    private void writeEmptyWorkbook(ZipOutputStream zip, String fileName) throws IOException {
        zip.putNextEntry(new ZipEntry(fileName));
        try (SXSSFWorkbook workbook = xlsxRenderer.newWorkbook()) {
            Sheet sheet = xlsxRenderer.createSheet(
                    workbook, "已答卷", List.of("说明"), new int[]{40}, xlsxRenderer.newSheetNameSet());
            xlsxRenderer.writeRow(sheet, 1, List.of("没有符合条件的答卷"));
            xlsxRenderer.finish(sheet, 2);
            workbook.write(nonClosing(zip));
        }
        zip.closeEntry();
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
}

package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.service.AdminAnswerExportService;
import com.guizhou.survey.exam.service.AdminAnswerQuerySupport;
import com.guizhou.survey.exam.service.AdminAnswerQuerySupport.UnsubmittedAssignment;
import com.guizhou.survey.exam.service.AnswerExportRowRenderer;
import com.guizhou.survey.exam.service.AnswerXlsxRenderer;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 管理端导出：数据库分批读取，跨服务用户摘要也按批补齐。 */
@Service
@RequiredArgsConstructor
public class AdminAnswerExportServiceImpl implements AdminAnswerExportService {
    private static final int ANSWER_BATCH_SIZE = 500;
    private static final int USER_BATCH_SIZE = 1000;

    private final AnswerMapper answerMapper;
    private final AdminAnswerQuerySupport querySupport;
    private final QuestionClient questionClient;
    private final AnswerExportRowRenderer rowRenderer;
    private final AnswerXlsxRenderer xlsxRenderer;

    @Override
    public void exportSubmittedWorkbook(AnswerPageRequestDTO query, OutputStream outputStream) throws IOException {
        requireAdmin();
        List<Long> matchedUserIds = querySupport.matchedSubmittedUserIds(query);
        List<Integer> questionnaireIds = query.getQuestionnaireId() != null
                ? List.of(query.getQuestionnaireId())
                : matchedUserIds != null && matchedUserIds.isEmpty()
                        ? List.of()
                        : submittedQuestionnaireIds(query, matchedUserIds);

        try (SXSSFWorkbook workbook = xlsxRenderer.newWorkbook()) {
            if (questionnaireIds.isEmpty()) {
                AnswerExportRowRenderer.SubmittedLayout emptyLayout = rowRenderer.buildSubmittedLayout(List.of());
                var sheet = xlsxRenderer.createSheet(
                        workbook, "已答卷", emptyLayout, xlsxRenderer.newSheetNameSet());
                xlsxRenderer.finish(sheet, 1);
            } else {
                var usedNames = xlsxRenderer.newSheetNameSet();
                for (Integer questionnaireId : questionnaireIds) {
                    QuestionnairePaperDTO paper = questionClient.paper(questionnaireId).orThrow();
                    AnswerExportRowRenderer.SubmittedLayout layout = rowRenderer.buildSubmittedLayout(List.of(paper));
                    var sheet = xlsxRenderer.createSheet(workbook, paper.getName(), layout, usedNames);
                    int rowIndex = writeSubmittedSheetRows(
                            sheet, query, matchedUserIds, questionnaireId, paper, layout);
                    xlsxRenderer.finish(sheet, rowIndex);
                }
            }
            workbook.write(outputStream);
        }
    }

    @Override
    public void exportUnsubmittedWorkbook(UnsubmittedPageRequestDTO query, OutputStream outputStream)
            throws IOException {
        requireAdmin();
        Map<Integer, String> questionnaireNames = querySupport.questionnaireNames(
                querySupport.questionnaireIds(query));

        try (SXSSFWorkbook workbook = xlsxRenderer.newWorkbook()) {
            List<String> headers = List.of(
                    "用户ID", "账号", "姓名", "学校", "市/州", "区县", "问卷ID", "问卷名称");
            int[] widths = {18, 18, 12, 28, 18, 14, 18, 24};
            var sheet = xlsxRenderer.createSheet(
                    workbook, "未答卷人员", headers, widths, xlsxRenderer.newSheetNameSet());
            int[] rowIndex = {1};
            List<UnsubmittedAssignment> batch = new ArrayList<>(USER_BATCH_SIZE);
            querySupport.forEachUnsubmittedAssignment(query, assignment -> {
                batch.add(assignment);
                if (batch.size() >= USER_BATCH_SIZE) {
                    rowIndex[0] = writeUnsubmittedRows(
                            sheet, rowIndex[0], batch, questionnaireNames);
                    batch.clear();
                }
            });
            if (!batch.isEmpty()) {
                rowIndex[0] = writeUnsubmittedRows(
                        sheet, rowIndex[0], batch, questionnaireNames);
            }
            xlsxRenderer.finish(sheet, rowIndex[0]);
            workbook.write(outputStream);
        }
    }

    private int writeUnsubmittedRows(
            org.apache.poi.ss.usermodel.Sheet sheet,
            int rowIndex,
            List<UnsubmittedAssignment> batch,
            Map<Integer, String> questionnaireNames) {
        Map<Long, UserBriefVO> users = querySupport.usersByIds(
                batch.stream().map(UnsubmittedAssignment::userId).distinct().toList());
        for (UnsubmittedAssignment assignment : batch) {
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
            xlsxRenderer.writeRow(sheet, rowIndex++, values);
        }
        return rowIndex;
    }

    private void requireAdmin() {
        LoginUser user = UserContext.require();
        if (!Roles.ADMIN.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可导出答卷数据");
        }
    }

    private LambdaQueryWrapper<Answer> submittedWrapper(
            AnswerPageRequestDTO query, List<Long> matchedUserIds, Integer questionnaireId) {
        return submittedFilter(query, matchedUserIds)
                .select(Answer::getId, Answer::getUserId, Answer::getQuestionnaireId,
                        Answer::getAnswers, Answer::getCreateTime)
                .eq(questionnaireId != null, Answer::getQuestionnaireId, questionnaireId)
                .orderByDesc(Answer::getCreateTime, Answer::getId);
    }

    private LambdaQueryWrapper<Answer> submittedFilter(AnswerPageRequestDTO query, List<Long> matchedUserIds) {
        return new LambdaQueryWrapper<Answer>()
                .eq(query.getUserId() != null, Answer::getUserId, query.getUserId())
                .in(matchedUserIds != null, Answer::getUserId, matchedUserIds);
    }

    private List<Integer> submittedQuestionnaireIds(AnswerPageRequestDTO query, List<Long> matchedUserIds) {
        return answerMapper.selectList(submittedFilter(query, matchedUserIds)
                        .select(Answer::getQuestionnaireId)
                        .groupBy(Answer::getQuestionnaireId))
                .stream()
                .map(Answer::getQuestionnaireId)
                .distinct()
                .sorted()
                .toList();
    }

    private int writeSubmittedSheetRows(
            org.apache.poi.ss.usermodel.Sheet sheet,
            AnswerPageRequestDTO query,
            List<Long> matchedUserIds,
            Integer questionnaireId,
            QuestionnairePaperDTO paper,
            AnswerExportRowRenderer.SubmittedLayout layout) {
        if (matchedUserIds != null && matchedUserIds.isEmpty()) {
            return 1;
        }
        int rowIndex = 1;
        int pageNumber = 1;
        while (true) {
            Page<Answer> page = answerMapper.selectPage(
                    new Page<>(pageNumber, ANSWER_BATCH_SIZE, false),
                    submittedWrapper(query, matchedUserIds, questionnaireId));
            List<Answer> records = page.getRecords();
            if (records == null || records.isEmpty()) {
                break;
            }
            Map<Long, UserBriefVO> users = querySupport.usersByIds(
                    records.stream().map(Answer::getUserId).distinct().toList());
            for (Answer answer : records) {
                xlsxRenderer.writeRow(sheet, rowIndex++,
                        rowRenderer.submittedRowValues(answer, users.get(answer.getUserId()), paper, layout));
            }
            if (records.size() < ANSWER_BATCH_SIZE) {
                break;
            }
            pageNumber++;
        }
        return rowIndex;
    }

}

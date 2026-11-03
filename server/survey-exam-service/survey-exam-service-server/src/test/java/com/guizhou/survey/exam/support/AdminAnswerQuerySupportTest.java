package com.guizhou.survey.exam.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.mapper.UnsubmittedAnswerMapper;
import com.guizhou.survey.exam.mapper.model.UnsubmittedAnswerRow;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport.UnsubmittedAssignment;
import com.guizhou.survey.question.api.client.QuestionClient;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAnswerQuerySupportTest {
    @Mock private AnswerMapper answerMapper;
    @Mock private UnsubmittedAnswerMapper unsubmittedAnswerMapper;
    @Mock private AuthUserClient authUserClient;
    @Mock private QuestionClient questionClient;

    @BeforeAll
    static void initTableMetadata() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), "query-support-test"), Answer.class);
    }

    @Test
    void questionnaireIdsTakePrecedenceAndAreDistinctSorted() {
        AdminAnswerQuerySupport support = support();
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireId(9);
        query.setQuestionnaireIds(List.of(5, 1, 5));

        assertEquals(List.of(1, 5), support.questionnaireIds(query));

        query.setQuestionnaireIds(null);
        assertEquals(List.of(9), support.questionnaireIds(query));

        query.setQuestionnaireId(null);
        assertThrows(BizException.class, () -> support.questionnaireIds(query));
    }

    @Test
    void delegatesSchoolFilterToAuthAndBoundsCandidateCount() {
        when(authUserClient.listIdsByCondition(any())).thenReturn(Result.ok(List.of(10L)));

        AnswerPageRequestDTO query = new AnswerPageRequestDTO();
        query.setQuestionnaireId(1);
        query.setSchoolName("  guiyang  ");

        assertEquals(List.of(10L), support().matchedSubmittedUserIds(query));
        ArgumentCaptor<ExamUserIdQueryDTO> captor = ArgumentCaptor.forClass(ExamUserIdQueryDTO.class);
        verify(authUserClient).listIdsByCondition(captor.capture());
        assertEquals("guiyang", captor.getValue().getSchoolName());
        assertEquals(1, captor.getValue().getQuestionnaireId());
        assertEquals(5001, captor.getValue().getLimit());
    }

    @Test
    void unsubmittedPageUsesRealtimeAntiJoinAndCurrentTotal() {
        when(unsubmittedAnswerMapper.selectPage(
                eq(1), eq("张"), eq("贵阳市"), eq("云岩区"), eq("实验"),
                eq(0L), eq(10)))
                .thenReturn(List.of(row(20L, 2)));
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setRealName(" 张 ");
        query.setCity(" 贵阳市 ");
        query.setCounty(" 云岩区 ");
        query.setSchoolName(" 实验 ");
        query.setPage(1);
        query.setSize(10);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertEquals(2, result.total());
        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), result.assignments());
        verify(authUserClient, never()).listIdsByCondition(any());
    }

    @Test
    void pagePastEndFallsBackToExactCountAndLastPage() {
        when(unsubmittedAnswerMapper.selectPage(1, null, null, null, null, 20L, 10))
                .thenReturn(List.of());
        when(unsubmittedAnswerMapper.selectCount(1, null, null, null, null)).thenReturn(12L);
        when(unsubmittedAnswerMapper.selectPage(1, null, null, null, null, 10L, 10))
                .thenReturn(List.of(row(20L, 12)));
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setPage(3);
        query.setSize(10);

        AdminAnswerQuerySupport.UnsubmittedPageResult result =
                support().unsubmittedPage(query);

        assertEquals(12, result.total());
        assertEquals(List.of(new UnsubmittedAssignment(1, 20L)), result.assignments());
    }

    @Test
    void streamingExportNoLongerRejectsMoreThanFiveThousandUsers() {
        List<Long> candidateIds = LongStream.rangeClosed(1, 5001).boxed().toList();
        when(authUserClient.listIdsByCondition(any()))
                .thenReturn(Result.ok(candidateIds), Result.ok(List.of()));
        when(answerMapper.selectList(any())).thenReturn(List.of());
        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(1));
        query.setRealName("张");
        List<UnsubmittedAssignment> assignments = new ArrayList<>();

        support().forEachUnsubmittedAssignment(query, assignments::add);

        assertEquals(5001, assignments.size());
    }

    private AdminAnswerQuerySupport support() {
        return new AdminAnswerQuerySupport(
                answerMapper, unsubmittedAnswerMapper, authUserClient, questionClient);
    }

    private static UnsubmittedAnswerRow row(long userId, long total) {
        UnsubmittedAnswerRow row = new UnsubmittedAnswerRow();
        row.setUserId(userId);
        row.setTotalRows(total);
        return row;
    }
}

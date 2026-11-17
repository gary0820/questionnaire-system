package com.guizhou.survey.exam.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.util.MojibakeRepair;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionInputConfigDTO;
import com.guizhou.survey.question.api.dto.QuestionInputFieldDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixItemDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnswerExportRowRendererTest {
    private final AnswerExportRowRenderer renderer = new AnswerExportRowRenderer(new ObjectMapper());

    @Test
    void rendersReadableAnswersAndRepairsLegacyMojibake() throws Exception {
        Answer answer = new Answer();
        answer.setId(8_453_268_127_938_050_048L);
        answer.setUserId(10L);
        answer.setQuestionnaireId(1);
        answer.setCreateTime(LocalDateTime.of(2026, 11, 2, 18, 39, 28));
        answer.setAnswers("""
                [{"questionId":1,"value":"A"},
                 {"questionId":2,"value":["A","B"]},
                 {"questionId":3,"value":{"R1":"2"}},
                 {"questionId":4,"value":"å¸Œæœ›èƒ½æœ‰æ›´å¤šçš„è¯¾å¤–æ´»åŠ¨"}]
                """);
        UserBriefVO user = new UserBriefVO(10L, "gy001_s01", "张伟",
                "贵阳市第一中学", "贵阳市", "云岩区");

        QuestionnairePaperDTO paper = paper();
        AnswerExportRowRenderer.SubmittedLayout layout = renderer.buildSubmittedLayout(List.of(paper));
        List<Object> values = renderer.submittedRowValues(answer, user, paper, layout);

        assertTrue(layout.questionHeaders().contains("A1 你的性别是？"));
        assertTrue(values.contains("男"));
        assertTrue(values.contains("美术；音乐"));
        assertTrue(values.contains("经常"));
        assertTrue(values.contains("希望能有更多的课外活动"));
        assertFalse(values.contains("8453268127938050048"));
    }

    @Test
    void leavesOtherQuestionnaireColumnsBlankInsteadOfUnanswered() throws Exception {
        QuestionnairePaperDTO studentPaper = paper();
        QuestionnairePaperDTO teacherPaper = new QuestionnairePaperDTO();
        teacherPaper.setName("教师问卷");
        teacherPaper.setQuestions(List.of(question(99, "A1", "您的性别？", 1,
                option("A", "男"), option("B", "女"))));
        Answer answer = new Answer();
        answer.setAnswers("[{\"questionId\":1,\"value\":\"A\"}]");
        UserBriefVO user = new UserBriefVO(10L, "student", "张伟", "学校", "市", "区县");

        AnswerExportRowRenderer.SubmittedLayout layout = renderer.buildSubmittedLayout(
                List.of(studentPaper, teacherPaper));
        List<Object> values = renderer.submittedRowValues(answer, user, studentPaper, layout);
        assertEquals("", values.getLast());
    }

    @Test
    void reusesConvertedAnswerColumnsWithoutSharingUserFields() {
        QuestionnairePaperDTO paper = paper();
        AnswerExportRowRenderer.SubmittedLayout layout =
                renderer.buildSubmittedLayout(List.of(paper));
        AnswerExportRowRenderer.SubmittedRowValueResolver resolver =
                renderer.submittedRowValueResolver(paper, layout);
        String answers = """
                [{"questionId":1,"value":"A"},
                 {"questionId":2,"value":["A","B"]},
                 {"questionId":3,"value":{"R1":"2"}}]
                """;
        Answer first = answerWithJson(answers, 10L);
        Answer second = answerWithJson(answers, 20L);

        List<Object> firstRow = resolver.resolve(first,
                new UserBriefVO(10L, "first", "张伟", "学校甲", "市", "区县"));
        List<Object> secondRow = resolver.resolve(second,
                new UserBriefVO(20L, "second", "李静", "学校乙", "市", "区县"));

        assertEquals("first", firstRow.getFirst());
        assertEquals("second", secondRow.getFirst());
        assertEquals("男", firstRow.get(8));
        assertEquals("男", secondRow.get(8));
        assertEquals("美术；音乐", firstRow.get(9));
        assertEquals("美术；音乐", secondRow.get(9));
    }

    @Test
    void doesNotChangeNormalChineseOrAsciiText() {
        assertEquals("希望能有更多的课外活动", MojibakeRepair.repair("希望能有更多的课外活动"));
        assertEquals("normal text", MojibakeRepair.repair("normal text"));
        assertEquals("老师讲课很有趣", MojibakeRepair.repair("è€å¸ˆè®²è¯¾å¾ˆæœ‰è¶£"));
    }

    @Test
    void mergesMultiInputAndKeepsOtherSelectionColumnsWithNumericZero() {
        QuestionDTO multi = question(13, "13", "教师人数", 7);
        multi.setInputCfg(config(field("a", "骨干"), field("b", "高级")));
        QuestionDTO choice = question(14, "14", "课题数量", 8, option("A", "国家级"), option("B", "省级"));
        choice.setInputCfg(config(field("A", "国家级")));
        QuestionDTO single = question(22, "22", "图书室", 9, option("A", "是"), option("B", "否"));
        single.setInputCfg(config(field("quantity", "藏书量")));
        QuestionnairePaperDTO paper = new QuestionnairePaperDTO();
        paper.setName("校长问卷");
        paper.setQuestions(List.of(multi, choice, single));
        Answer answer = answerWithJson("""
                [{"questionId":13,"value":{"a":0,"b":3}},
                 {"questionId":14,"value":{"selected":["A"],"values":{"A":2}}},
                 {"questionId":22,"value":{"selected":"B","quantity":0}}]
                """, 1L);
        AnswerExportRowRenderer.SubmittedLayout layout = renderer.buildSubmittedLayout(List.of(paper));
        List<Object> values = renderer.submittedRowValues(answer, null, paper, layout);
        assertEquals(6, layout.questionHeaders().size());
        assertEquals(List.of("0；3", "是", 2, "否", "否", 0), values.subList(8, values.size()));
        assertEquals("13 教师人数", layout.questionHeaders().getFirst());
    }

    @Test
    void keepsBlankPositionsAndQuotesDelimitersInMultiInput() {
        QuestionDTO multi = question(13, "13", "内容", 7);
        multi.setInputCfg(config(field("a", "甲"), field("b", "乙"), field("c", "丙"), field("d", "丁")));
        QuestionnairePaperDTO paper = new QuestionnairePaperDTO();
        paper.setQuestions(List.of(multi));
        Answer answer = answerWithJson("""
                [{"questionId":13,"value":{"a":"甲；乙","b":0,"d":"\\\"x\\\""}}]
                """, 1L);
        var layout = renderer.buildSubmittedLayout(List.of(paper));
        assertEquals("\"甲；乙\"；0；；\"\"\"x\"\"\"",
                renderer.submittedRowValues(answer, null, paper, layout).get(8));
    }

    @Test
    void expandsMatrixRowsAndKeepsSectionsAligned() {
        QuestionDTO matrix = matrixQuestion();
        matrix.setSection("第二部分");
        matrix.getMatrixCfg().setRows(List.of(item("R1", "快乐"), item("R2", "烦恼"), item("R3", "疲劳")));
        QuestionnairePaperDTO paper = new QuestionnairePaperDTO();
        paper.setQuestions(List.of(matrix));
        Answer answer = answerWithJson("[{\"questionId\":3,\"value\":{\"R1\":\"2\",\"R2\":\"unknown\"}}]", 1L);
        var layout = renderer.buildSubmittedLayout(List.of(paper));
        assertEquals(List.of("第二部分", "第二部分", "第二部分"), layout.sections());
        assertTrue(layout.questionHeaders().get(1).endsWith(" / 烦恼"));
        assertEquals(List.of("经常", "unknown", "未作答"),
                renderer.submittedRowValues(answer, null, paper, layout).subList(8, 11));
    }

    private QuestionInputConfigDTO config(QuestionInputFieldDTO... fields) {
        QuestionInputConfigDTO config = new QuestionInputConfigDTO();
        config.setFields(List.of(fields));
        config.setFixedValues(Map.of());
        return config;
    }

    private QuestionInputFieldDTO field(String key, String label) {
        QuestionInputFieldDTO field = new QuestionInputFieldDTO();
        field.setKey(key);
        field.setLabel(label);
        field.setType("integer");
        field.setRequired(true);
        return field;
    }

    private QuestionnairePaperDTO paper() {
        QuestionnairePaperDTO paper = new QuestionnairePaperDTO();
        paper.setName("小学学生问卷");
        paper.setQuestions(List.of(
                question(1, "A1", "你的性别是？", 1,
                        option("A", "男"), option("B", "女")),
                question(2, "B3", "你参加过哪些兴趣班？", 2,
                        option("A", "美术"), option("B", "音乐")),
                matrixQuestion(),
                question(4, "C2", "你想对老师说什么？", 4)
        ));
        return paper;
    }

    private Answer answerWithJson(String answers, long userId) {
        Answer answer = new Answer();
        answer.setUserId(userId);
        answer.setAnswers(answers);
        answer.setCreateTime(LocalDateTime.of(2026, 11, 2, 18, 39, 28));
        return answer;
    }

    private QuestionDTO question(int id, String qNo, String title, int qType,
                                 QuestionOptionDTO... options) {
        QuestionDTO question = new QuestionDTO();
        question.setId(id);
        question.setQNo(qNo);
        question.setTitle(title);
        question.setQType(qType);
        question.setOptions(List.of(options));
        return question;
    }

    private QuestionDTO matrixQuestion() {
        QuestionDTO question = question(3, "C1", "最近一个月，你的感受如何？", 5);
        QuestionMatrixItemDTO row = item("R1", "我感到快乐");
        QuestionMatrixItemDTO col = item("2", "经常");
        QuestionMatrixDTO matrix = new QuestionMatrixDTO();
        matrix.setRows(List.of(row));
        matrix.setCols(List.of(col));
        question.setMatrixCfg(matrix);
        return question;
    }

    private QuestionOptionDTO option(String key, String label) {
        QuestionOptionDTO option = new QuestionOptionDTO();
        option.setKey(key);
        option.setLabel(label);
        return option;
    }

    private QuestionMatrixItemDTO item(String key, String label) {
        QuestionMatrixItemDTO item = new QuestionMatrixItemDTO();
        item.setKey(key);
        item.setLabel(label);
        return item;
    }
}

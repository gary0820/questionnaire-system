package com.guizhou.survey.exam.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixItemDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import org.junit.jupiter.api.Test;

import java.io.StringWriter;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnswerCsvRendererTest {
    private final AnswerCsvRenderer renderer = new AnswerCsvRenderer(new ObjectMapper());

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

        StringWriter writer = new StringWriter();
        renderer.writeSubmittedHeader(writer);
        renderer.writeSubmittedRow(writer, answer, user, paper());
        String csv = writer.toString();

        assertTrue(csv.startsWith("\uFEFF"));
        assertTrue(csv.contains("8453268127938050048"));
        assertTrue(csv.contains("男 [A]"));
        assertTrue(csv.contains("美术 [A]；音乐 [B]"));
        assertTrue(csv.contains("我感到快乐：经常 [2]"));
        assertTrue(csv.contains("希望能有更多的课外活动"));
    }

    @Test
    void preventsSpreadsheetFormulaInjection() throws Exception {
        StringWriter writer = new StringWriter();
        renderer.writeUnsubmittedHeader(writer);
        renderer.writeUnsubmittedRow(writer, 20L, new UserBriefVO(
                20L, "=HYPERLINK(\"https://example.com\")", "测试", "学校", "市", "区县"));

        assertTrue(writer.toString().contains("\"'=HYPERLINK(\"\"https://example.com\"\")\""));
    }

    @Test
    void doesNotChangeNormalChineseOrAsciiText() {
        assertEquals("希望能有更多的课外活动", MojibakeRepair.repair("希望能有更多的课外活动"));
        assertEquals("normal text", MojibakeRepair.repair("normal text"));
        assertEquals("老师讲课很有趣", MojibakeRepair.repair("è€å¸ˆè®²è¯¾å¾ˆæœ‰è¶£"));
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

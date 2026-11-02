package com.guizhou.survey.exam.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.exam.api.vo.AnswerDetailVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.util.MojibakeRepair;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixItemDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 把答卷记录转换成 Excel 可读的行和题目列。 */
@Component
@RequiredArgsConstructor
public class AnswerExportRowRenderer {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final TypeReference<List<AnswerDetailVO.AnswerItem>> ANSWER_ITEMS = new TypeReference<>() {};
    private static final int SINGLE = 1;
    private static final int MULTIPLE = 2;
    private static final int SCALE = 3;
    private static final int TEXT = 4;
    private static final int MATRIX = 5;
    private static final int ATTENTION = 6;

    private final ObjectMapper objectMapper;

    /** 已答卷的所有题目列，题目 ID 作为内部定位键，不直接输出。 */
    public record SubmittedLayout(List<Integer> questionIds,
                                  Map<Integer, QuestionDTO> questionById,
                                  List<String> questionHeaders) {
    }

    public SubmittedLayout buildSubmittedLayout(List<QuestionnairePaperDTO> papers) {
        List<QuestionColumn> columns = new ArrayList<>();
        for (QuestionnairePaperDTO paper : papers) {
            if (paper == null || paper.getQuestions() == null) {
                continue;
            }
            for (QuestionDTO question : paper.getQuestions()) {
                if (question.getId() != null) {
                    columns.add(new QuestionColumn(paper, question));
                }
            }
        }

        Map<String, Long> repeatedHeaders = columns.stream()
                .collect(Collectors.groupingBy(column -> baseQuestionHeader(column.question()), Collectors.counting()));
        List<Integer> questionIds = columns.stream().map(column -> column.question().getId()).toList();
        Map<Integer, QuestionDTO> questionById = columns.stream().collect(Collectors.toMap(
                column -> column.question().getId(), QuestionColumn::question, (left, right) -> left,
                LinkedHashMap::new));
        List<String> headers = columns.stream()
                .map(column -> repeatedHeaders.get(baseQuestionHeader(column.question())) > 1
                        ? Objects.toString(column.paper().getName(), "未命名问卷")
                                + " / " + baseQuestionHeader(column.question())
                        : baseQuestionHeader(column.question()))
                .toList();
        return new SubmittedLayout(List.copyOf(questionIds), Map.copyOf(questionById), headers);
    }

    /** 已答卷 Excel 行值，固定列在前、题目列在后。 */
    public List<Object> submittedRowValues(Answer answer, UserBriefVO user,
                                           QuestionnairePaperDTO paper, SubmittedLayout layout) {
        List<AnswerDetailVO.AnswerItem> answers = parseAnswers(answer.getAnswers());
        Map<Integer, Object> valueByQuestion = new HashMap<>();
        answers.forEach(item -> valueByQuestion.put(item.getQuestionId(), item.getValue()));
        Set<Integer> applicableQuestionIds = paper == null || paper.getQuestions() == null
                ? Set.of()
                : paper.getQuestions().stream().map(QuestionDTO::getId).collect(Collectors.toSet());
        List<Object> row = new ArrayList<>(7 + layout.questionIds().size());
        row.add(user == null ? null : user.getUsername());
        row.add(user == null ? null : user.getRealName());
        row.add(user == null ? null : user.getSchoolName());
        row.add(user == null ? null : user.getCity());
        row.add(user == null ? null : user.getCounty());
        row.add(paper == null ? null : paper.getName());
        row.add(answer.getCreateTime() == null ? null : TIME_FORMAT.format(answer.getCreateTime()));
        for (Integer questionId : layout.questionIds()) {
            row.add(applicableQuestionIds.contains(questionId)
                    ? readableAnswer(layout.questionById().get(questionId), valueByQuestion.get(questionId))
                    : "");
        }
        return row;
    }

    private List<AnswerDetailVO.AnswerItem> parseAnswers(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, ANSWER_ITEMS);
        } catch (Exception exception) {
            return List.of();
        }
    }

    private String readableAnswer(QuestionDTO question, Object rawValue) {
        if (question == null) {
            return "未作答";
        }
        if (rawValue == null || (rawValue instanceof String text && text.isBlank())) {
            return "未作答";
        }
        Integer type = question.getQType();
        if (type != null && type == MULTIPLE) {
            return formatMultiple(question.getOptions(), rawValue);
        }
        if (type != null && type == MATRIX) {
            return formatMatrix(question.getMatrixCfg(), rawValue);
        }
        if (type != null && (type == SINGLE || type == SCALE || type == ATTENTION)) {
            return formatOption(question.getOptions(), rawValue);
        }
        if (type != null && type == TEXT) {
            return MojibakeRepair.repair(String.valueOf(rawValue));
        }
        return scalar(rawValue);
    }

    private String formatMultiple(List<QuestionOptionDTO> options, Object rawValue) {
        if (!(rawValue instanceof Collection<?> values) || values.isEmpty()) {
            return scalar(rawValue);
        }
        return values.stream()
                .map(value -> formatOption(options, value))
                .collect(Collectors.joining("；"));
    }

    private String formatOption(List<QuestionOptionDTO> options, Object rawValue) {
        String key = MojibakeRepair.repair(String.valueOf(rawValue));
        if (key.startsWith("other:")) {
            return "其他：" + key.substring("other:".length());
        }
        if (options == null) {
            return key;
        }
        return options.stream()
                .filter(option -> key.equals(option.getKey()))
                .findFirst()
                .map(QuestionOptionDTO::getLabel)
                .orElse(key);
    }

    private String formatMatrix(QuestionMatrixDTO matrix, Object rawValue) {
        if (matrix == null || !(rawValue instanceof Map<?, ?> values) || values.isEmpty()) {
            return scalar(rawValue);
        }
        Map<String, String> rowLabel = axisLabels(matrix.getRows());
        Map<String, String> colLabel = axisLabels(matrix.getCols());
        return matrix.getRows().stream()
                .map(QuestionMatrixItemDTO::getKey)
                .filter(values::containsKey)
                .map(rowKey -> {
                    String colKey = String.valueOf(values.get(rowKey));
                    return rowLabel.getOrDefault(rowKey, rowKey) + "："
                            + colLabel.getOrDefault(colKey, colKey);
                })
                .collect(Collectors.joining("；"));
    }

    private Map<String, String> axisLabels(List<QuestionMatrixItemDTO> items) {
        if (items == null) {
            return Map.of();
        }
        return items.stream().collect(Collectors.toMap(
                QuestionMatrixItemDTO::getKey, QuestionMatrixItemDTO::getLabel, (left, right) -> left));
    }

    private String scalar(Object value) {
        if (value == null) {
            return "未作答";
        }
        return MojibakeRepair.repair(String.valueOf(value));
    }

    private String baseQuestionHeader(QuestionDTO question) {
        List<String> parts = new ArrayList<>();
        if (question.getQNo() != null && !question.getQNo().isBlank()) {
            parts.add(question.getQNo());
        }
        if (question.getTitle() != null && !question.getTitle().isBlank()) {
            parts.add(question.getTitle());
        }
        return parts.isEmpty() ? "题目" + question.getId() : String.join(" ", parts);
    }

    private record QuestionColumn(QuestionnairePaperDTO paper, QuestionDTO question) {
    }
}

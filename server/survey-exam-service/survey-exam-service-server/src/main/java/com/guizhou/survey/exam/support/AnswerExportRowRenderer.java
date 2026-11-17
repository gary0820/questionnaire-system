package com.guizhou.survey.exam.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.exam.api.vo.AnswerDetailVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.util.MojibakeRepair;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionInputFieldDTO;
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
    private static final int MULTI_INPUT = 7;
    private static final int MULTIPLE_INPUT = 8;
    private static final int SINGLE_NUMBER = 9;

    private final ObjectMapper objectMapper;

    /** 已答卷的所有题目列，题目 ID 作为内部定位键，不直接输出。 */
    public record SubmittedLayout(List<Integer> questionIds,
                                  Map<Integer, QuestionDTO> questionById,
                                  List<String> questionHeaders,
                                  List<String> partKeys,
                                  List<String> sections) {
    }

    public SubmittedLayout buildSubmittedLayout(List<QuestionnairePaperDTO> papers) {
        List<QuestionColumn> columns = new ArrayList<>();
        for (QuestionnairePaperDTO paper : papers) {
            if (paper == null || paper.getQuestions() == null) {
                continue;
            }
            for (QuestionDTO question : paper.getQuestions()) {
                if (question.getId() != null) {
                    Integer type = question.getQType();
                    if (Integer.valueOf(MULTI_INPUT).equals(type) && question.getInputCfg() != null) {
                        columns.add(new QuestionColumn(paper, question, "multi-input", ""));
                    } else if (Integer.valueOf(MATRIX).equals(type) && question.getMatrixCfg() != null
                            && question.getMatrixCfg().getRows() != null
                            && !question.getMatrixCfg().getRows().isEmpty()) {
                        for (QuestionMatrixItemDTO row : question.getMatrixCfg().getRows()) {
                            columns.add(new QuestionColumn(paper, question, "matrix:" + row.getKey(), row.getLabel()));
                        }
                    } else if (Integer.valueOf(MULTIPLE_INPUT).equals(type) && question.getInputCfg() != null) {
                        for (QuestionOptionDTO option : question.getOptions()) {
                            columns.add(new QuestionColumn(paper, question, "selected:" + option.getKey(),
                                    option.getLabel() + "（是否选择）"));
                            for (QuestionInputFieldDTO field : question.getInputCfg().getFields()) {
                                if (field.getKey().equals(option.getKey())) {
                                    columns.add(new QuestionColumn(paper, question, "input:" + option.getKey(),
                                            option.getLabel() + "（填写内容）"));
                                }
                            }
                        }
                    } else if (Integer.valueOf(SINGLE_NUMBER).equals(type) && question.getInputCfg() != null) {
                        columns.add(new QuestionColumn(paper, question, "choice", "选择"));
                        columns.add(new QuestionColumn(paper, question, "quantity",
                                question.getInputCfg().getFields().getFirst().getLabel()));
                    } else {
                        columns.add(new QuestionColumn(paper, question, "", ""));
                    }
                }
            }
        }

        Map<String, Long> repeatedHeaders = columns.stream()
                .collect(Collectors.groupingBy(this::columnHeader, Collectors.counting()));
        List<Integer> questionIds = columns.stream().map(column -> column.question().getId()).toList();
        Map<Integer, QuestionDTO> questionById = columns.stream().collect(Collectors.toMap(
                column -> column.question().getId(), QuestionColumn::question, (left, right) -> left,
                LinkedHashMap::new));
        List<String> headers = columns.stream()
                .map(column -> repeatedHeaders.get(columnHeader(column)) > 1
                        ? Objects.toString(column.paper().getName(), "未命名问卷")
                                + " / " + columnHeader(column)
                        : columnHeader(column))
                .toList();
        return new SubmittedLayout(List.copyOf(questionIds), Map.copyOf(questionById), headers,
                columns.stream().map(QuestionColumn::partKey).toList(),
                columns.stream().map(column -> Objects.toString(column.question().getSection(), "")).toList());
    }

    /** 已答卷 Excel 行值，固定列在前、题目列在后。 */
    public List<Object> submittedRowValues(Answer answer, UserBriefVO user,
                                           QuestionnairePaperDTO paper, SubmittedLayout layout) {
        return submittedRowValues(answer, user, paper, layout, null);
    }

    public List<Object> submittedRowValues(Answer answer, UserBriefVO user,
                                           QuestionnairePaperDTO paper, SubmittedLayout layout, String schoolId) {
        List<AnswerDetailVO.AnswerItem> answers = parseAnswers(answer.getAnswers());
        Map<Integer, Object> valueByQuestion = new HashMap<>();
        answers.forEach(item -> valueByQuestion.put(item.getQuestionId(), item.getValue()));
        /*
         * 导出时每个工作簿只对应一份问卷，题目集合与 layout 完全一致。
         * 这里仍保留跨问卷空列兼容逻辑，避免把其他问卷的题目误写成“未作答”。
         */
        Set<Integer> applicableQuestionIds = paper == null || paper.getQuestions() == null
                ? Set.of()
                : paper.getQuestions().stream().map(QuestionDTO::getId).collect(Collectors.toSet());
        return buildSubmittedRowValues(
                answer, user, paper, layout, valueByQuestion, applicableQuestionIds, schoolId);
    }

    /**
     * 为一份问卷创建行转换器。
     *
     * <p>真实答卷中选项组合、矩阵组合和固定文本会大量重复，缓存已转换的题目列
     * 可以避免对相同答案 JSON 反复执行 Jackson 解析和选项匹配。缓存按工作簿隔离，
     * 不会把不同问卷的题目结构混用；达到上限后整体清空，避免大导出无限占用内存。
     */
    public SubmittedRowValueResolver submittedRowValueResolver(
            QuestionnairePaperDTO paper, SubmittedLayout layout) {
        return new SubmittedRowValueResolver(paper, layout);
    }

    public final class SubmittedRowValueResolver {
        private static final int MAX_CACHED_ANSWER_LAYOUTS = 4_096;

        private final QuestionnairePaperDTO paper;
        private final SubmittedLayout layout;
        private final Map<String, List<Object>> answerColumnCache =
                new HashMap<>(MAX_CACHED_ANSWER_LAYOUTS);

        private SubmittedRowValueResolver(
                QuestionnairePaperDTO paper, SubmittedLayout layout) {
            this.paper = paper;
            this.layout = layout;
        }

        public List<Object> resolve(Answer answer, UserBriefVO user) {
            return resolve(answer, user, null);
        }

        public List<Object> resolve(Answer answer, UserBriefVO user, String schoolId) {
            String cacheKey = answer.getAnswers() == null ? "" : answer.getAnswers();
            List<Object> answerColumns = answerColumnCache.get(cacheKey);
            if (answerColumns == null) {
                answerColumns = buildAnswerColumns(answer.getAnswers());
                if (answerColumnCache.size() >= MAX_CACHED_ANSWER_LAYOUTS) {
                    answerColumnCache.clear();
                }
                answerColumnCache.put(cacheKey, answerColumns);
            }

            List<Object> row = new ArrayList<>(8 + answerColumns.size());
            row.add(user == null ? null : user.getUsername());
            row.add(user == null ? null : user.getRealName());
            row.add(user == null ? null : user.getSchoolName());
            row.add(schoolId);
            row.add(user == null ? null : user.getCity());
            row.add(user == null ? null : user.getCounty());
            row.add(paper == null ? null : paper.getName());
            row.add(answer.getCreateTime() == null
                    ? null
                    : TIME_FORMAT.format(answer.getCreateTime()));
            row.addAll(answerColumns);
            return row;
        }

        private List<Object> buildAnswerColumns(String answerJson) {
            List<AnswerDetailVO.AnswerItem> answers = parseAnswers(answerJson);
            Map<Integer, Object> valueByQuestion = new HashMap<>();
            answers.forEach(item -> valueByQuestion.put(item.getQuestionId(), item.getValue()));
            List<Object> columns = new ArrayList<>(layout.questionIds().size());
            for (int index = 0; index < layout.questionIds().size(); index++) {
                Integer questionId = layout.questionIds().get(index);
                columns.add(readableAnswer(
                        layout.questionById().get(questionId), valueByQuestion.get(questionId),
                        layout.partKeys().get(index)));
            }
            return List.copyOf(columns);
        }
    }

    private List<Object> buildSubmittedRowValues(
            Answer answer,
            UserBriefVO user,
            QuestionnairePaperDTO paper,
            SubmittedLayout layout,
            Map<Integer, Object> valueByQuestion,
            Set<Integer> applicableQuestionIds,
            String schoolId) {
        List<Object> row = new ArrayList<>(8 + layout.questionIds().size());
        row.add(user == null ? null : user.getUsername());
        row.add(user == null ? null : user.getRealName());
        row.add(user == null ? null : user.getSchoolName());
        row.add(schoolId);
        row.add(user == null ? null : user.getCity());
        row.add(user == null ? null : user.getCounty());
        row.add(paper == null ? null : paper.getName());
        row.add(answer.getCreateTime() == null ? null : TIME_FORMAT.format(answer.getCreateTime()));
        for (int index = 0; index < layout.questionIds().size(); index++) {
            Integer questionId = layout.questionIds().get(index);
            row.add(applicableQuestionIds.contains(questionId)
                    ? readableAnswer(layout.questionById().get(questionId), valueByQuestion.get(questionId),
                            layout.partKeys().get(index))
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

    private Object readableAnswer(QuestionDTO question, Object rawValue, String partKey) {
        if (question == null) {
            return "未作答";
        }
        if (rawValue == null || (rawValue instanceof String text && text.isBlank())) {
            return "未作答";
        }
        Integer type = question.getQType();
        if (type != null && type == MATRIX && partKey.startsWith("matrix:")
                && rawValue instanceof Map<?, ?> values) {
            Object selected = values.get(partKey.substring("matrix:".length()));
            if (selected == null || selected instanceof String text && text.isBlank()) {
                return "未作答";
            }
            String key = String.valueOf(selected);
            List<QuestionMatrixItemDTO> cols = question.getMatrixCfg().getCols();
            return cols == null ? key : cols.stream().filter(col -> key.equals(col.getKey()))
                    .map(QuestionMatrixItemDTO::getLabel).findFirst().orElse(key);
        }
        if (rawValue instanceof Map<?, ?> values && type != null && type >= MULTI_INPUT && type <= SINGLE_NUMBER) {
            if ("multi-input".equals(partKey)) {
                return question.getInputCfg().getFields().stream().map(field -> {
                    Object item = values.get(field.getKey());
                    String value = item == null ? "" : scalar(item);
                    return value.contains("；") || value.contains("\"")
                            ? "\"" + value.replace("\"", "\"\"") + "\"" : value;
                }).collect(Collectors.joining("；"));
            }
            if (partKey.startsWith("selected:")) {
                String key = partKey.substring("selected:".length());
                return values.get("selected") instanceof Collection<?> selected && selected.contains(key) ? "是" : "否";
            }
            if (partKey.startsWith("input:")) {
                String key = partKey.substring("input:".length());
                Object item = values.get("values") instanceof Map<?, ?> inputs ? inputs.get(key) : null;
                return item == null ? "" : item instanceof Number ? item : scalar(item);
            }
            if ("choice".equals(partKey)) {
                return formatOption(question.getOptions(), values.get("selected"));
            }
            if ("quantity".equals(partKey)) {
                Object item = values.get("quantity");
                return item == null ? "" : item instanceof Number ? item : scalar(item);
            }
        }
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
            parts.add(question.getTitle().replaceAll("\\{\\{[A-Za-z0-9_-]+}}", "____"));
        }
        return parts.isEmpty() ? "题目" + question.getId() : String.join(" ", parts);
    }

    /** 生成重复标题判断和实际表头共用的列名称。 */
    private String columnHeader(QuestionColumn column) {
        String base = baseQuestionHeader(column.question());
        return column.partLabel().isBlank() ? base : base + " / " + column.partLabel();
    }

    private record QuestionColumn(QuestionnairePaperDTO paper, QuestionDTO question, String partKey, String partLabel) {
    }
}

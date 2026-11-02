package com.guizhou.survey.exam.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.exam.api.vo.AnswerDetailVO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixItemDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.Writer;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** 把答卷记录转成适合 Excel 打开的 UTF-8 CSV。 */
@Component
@RequiredArgsConstructor
public class AnswerCsvRenderer {
    static final String UTF8_BOM = "\uFEFF";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final TypeReference<List<AnswerDetailVO.AnswerItem>> ANSWER_ITEMS = new TypeReference<>() {};
    private static final int SINGLE = 1;
    private static final int MULTIPLE = 2;
    private static final int SCALE = 3;
    private static final int TEXT = 4;
    private static final int MATRIX = 5;
    private static final int ATTENTION = 6;

    private final ObjectMapper objectMapper;

    public void writeSubmittedHeader(Writer writer) throws IOException {
        writer.write(UTF8_BOM);
        writeRow(writer, "答卷ID", "账号", "姓名", "学校", "市", "区县", "问卷ID",
                "问卷名称", "提交时间", "作答明细", "答案JSON");
    }

    public void writeSubmittedRow(Writer writer, Answer answer, UserBriefVO user,
                                  QuestionnairePaperDTO paper) throws IOException {
        List<AnswerDetailVO.AnswerItem> answers = parseAnswers(answer.getAnswers());
        writeRow(writer,
                answer.getId(),
                user == null ? null : user.getUsername(),
                user == null ? null : user.getRealName(),
                user == null ? null : user.getSchoolName(),
                user == null ? null : user.getCity(),
                user == null ? null : user.getCounty(),
                answer.getQuestionnaireId(),
                paper == null ? null : paper.getName(),
                answer.getCreateTime() == null ? null : TIME_FORMAT.format(answer.getCreateTime()),
                readableAnswers(paper, answers),
                answer.getAnswers());
    }

    public void writeUnsubmittedHeader(Writer writer) throws IOException {
        writer.write(UTF8_BOM);
        writeRow(writer, "用户ID", "账号", "姓名", "学校", "市", "区县");
    }

    public void writeUnsubmittedRow(Writer writer, Long userId, UserBriefVO user) throws IOException {
        writeRow(writer,
                userId,
                user == null ? null : user.getUsername(),
                user == null ? null : user.getRealName(),
                user == null ? null : user.getSchoolName(),
                user == null ? null : user.getCity(),
                user == null ? null : user.getCounty());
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

    private String readableAnswers(QuestionnairePaperDTO paper, List<AnswerDetailVO.AnswerItem> answers) {
        if (paper == null || paper.getQuestions() == null || paper.getQuestions().isEmpty()) {
            return answers.stream()
                    .map(item -> "题目" + item.getQuestionId() + "：" + scalar(item.getValue()))
                    .collect(Collectors.joining(" | "));
        }

        Map<Integer, Object> valueByQuestion = new HashMap<>();
        answers.forEach(item -> valueByQuestion.put(item.getQuestionId(), item.getValue()));
        return paper.getQuestions().stream()
                .map(question -> questionPrefix(question) + readableAnswer(question, valueByQuestion.get(question.getId())))
                .collect(Collectors.joining(" | "));
    }

    private String questionPrefix(QuestionDTO question) {
        String number = question.getQNo() == null || question.getQNo().isBlank()
                ? "" : question.getQNo() + " ";
        return number + Objects.toString(question.getTitle(), "");
    }

    private String readableAnswer(QuestionDTO question, Object rawValue) {
        if (rawValue == null || (rawValue instanceof String text && text.isBlank())) {
            return "：未作答";
        }
        Integer type = question.getQType();
        if (type != null && type == MULTIPLE) {
            return "：" + formatMultiple(question.getOptions(), rawValue);
        }
        if (type != null && type == MATRIX) {
            return "：" + formatMatrix(question.getMatrixCfg(), rawValue);
        }
        if (type != null && (type == SINGLE || type == SCALE || type == ATTENTION)) {
            return "：" + formatOption(question.getOptions(), rawValue);
        }
        if (type != null && type == TEXT) {
            return "：" + MojibakeRepair.repair(String.valueOf(rawValue));
        }
        return "：" + scalar(rawValue);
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
                .map(option -> option.getLabel() + " [" + key + "]")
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
                            + colLabel.getOrDefault(colKey, colKey) + " [" + colKey + "]";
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

    private void writeRow(Writer writer, Object... values) throws IOException {
        for (int index = 0; index < values.length; index++) {
            if (index > 0) {
                writer.write(',');
            }
            writer.write(csv(values[index]));
        }
        writer.write("\r\n");
    }

    private String csv(Object rawValue) {
        String value = rawValue == null ? "" : String.valueOf(rawValue);
        if (!value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}

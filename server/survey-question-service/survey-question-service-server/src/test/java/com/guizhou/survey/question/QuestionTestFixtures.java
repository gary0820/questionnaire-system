package com.guizhou.survey.question;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionSaveRequestDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.config.QuestionJsonConfig;
import com.guizhou.survey.question.entity.Question;
import com.guizhou.survey.question.entity.QuestionRule;
import com.guizhou.survey.question.entity.Questionnaire;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.nio.file.Files;
import java.nio.file.Path;

/** 测试复用已冻结的文档示例，不额外维护另一份题库。@author question @since 2026-10-31 */
public final class QuestionTestFixtures {
    private QuestionTestFixtures() {
    }

    /** 与服务进程使用同样的严格JSON设置。 */
    public static ObjectMapper mapper() {
        Jackson2ObjectMapperBuilder builder = Jackson2ObjectMapperBuilder.json();
        new QuestionJsonConfig().questionJsonCustomizer().customize(builder);
        return builder.build();
    }

    /** Maven和IDE都从当前工程向上定位契约。 */
    public static QuestionnairePaperDTO paper(ObjectMapper mapper) throws Exception {
        Path directory = Path.of("").toAbsolutePath();
        while (directory != null) {
            Path fixture = directory.resolve("docs/question/questionnaire-sample.json");
            if (Files.exists(fixture)) {
                return mapper.readValue(fixture.toFile(), QuestionnairePaperDTO.class);
            }
            directory = directory.getParent();
        }
        throw new IllegalStateException("找不到题库契约示例");
    }

    /** 去除响应ID后得到合法题目入参。 */
    public static QuestionSaveRequestDTO request(QuestionDTO question, ObjectMapper mapper) {
        ObjectNode tree = mapper.valueToTree(question);
        tree.remove("id");
        return mapper.convertValue(tree, QuestionSaveRequestDTO.class);
    }

    /** 为Mapper mock准备与JSON列一致的持久层记录。 */
    public static Question entity(QuestionDTO dto, ObjectMapper mapper) throws Exception {
        Question entity = new Question();
        entity.setId(dto.getId());
        entity.setQuestionnaireId(dto.getQuestionnaireId());
        entity.setOrderNo(dto.getOrderNo());
        entity.setQNo(dto.getQNo());
        entity.setSection(dto.getSection());
        entity.setTitle(dto.getTitle());
        entity.setQType(dto.getQType());
        entity.setRequired(dto.getRequired());
        entity.setScoreType(dto.getScoreType());
        entity.setOptions(mapper.writeValueAsString(dto.getOptions()));
        entity.setMatrixCfg(dto.getMatrixCfg() == null ? null : mapper.writeValueAsString(dto.getMatrixCfg()));
        entity.setInputCfg(dto.getInputCfg() == null ? null : mapper.writeValueAsString(dto.getInputCfg()));
        return entity;
    }

    /** 纯单测中初始化Lambda列元数据，不连接数据库。 */
    public static void initializeTables() {
        for (Class<?> type : new Class<?>[]{Questionnaire.class, Question.class, QuestionRule.class}) {
            TableInfoHelper.initTableInfo(
                    new MapperBuilderAssistant(new MybatisConfiguration(), "question-test"), type);
        }
    }
}

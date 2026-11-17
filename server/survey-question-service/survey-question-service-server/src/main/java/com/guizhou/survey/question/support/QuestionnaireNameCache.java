package com.guizhou.survey.question.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.QuestionnaireSelectionState;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** 问卷目录名称缓存：按问卷目录版本失效，不设置 TTL，避免 7000 个学校账号各查一次目录。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuestionnaireNameCache {

    private static final TypeReference<List<QuestionnaireBriefDTO>> TYPE = new TypeReference<>() { };

    private final QuestionnaireMapper questionnaireMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public List<QuestionnaireBriefDTO> names(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return filter(readAll(), ids);
    }

    /** The manual sync must not depend on an earlier catalogue snapshot. */
    public List<QuestionnaireBriefDTO> freshNames(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return filter(loadFromDatabase(), ids);
    }

    private List<QuestionnaireBriefDTO> filter(List<QuestionnaireBriefDTO> all, List<Integer> ids) {
        Set<Integer> requested = ids.stream().filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return all.stream().filter(item -> requested.contains(item.getId())).toList();
    }

    private List<QuestionnaireBriefDTO> readAll() {
        QuestionnaireSelectionState state = new QuestionnaireSelectionState(redis);
        String version;
        try {
            version = state.version();
            if (version == null) return loadFromDatabase();
            String json = state.getNames();
            if (json != null) {
                return objectMapper.readValue(json, TYPE);
            }
        } catch (Exception e) {
            log.warn("问卷名称缓存读取失败，回源数据库", e);
            return loadFromDatabase();
        }
        List<QuestionnaireBriefDTO> rows = loadFromDatabase();
        try {
            state.putNames(version, objectMapper.writeValueAsString(rows));
        } catch (Exception e) {
            log.warn("问卷名称缓存写入失败", e);
        }
        return rows;
    }

    private List<QuestionnaireBriefDTO> loadFromDatabase() {
        return questionnaireMapper.selectList(
                        new LambdaQueryWrapper<Questionnaire>()
                                .select(Questionnaire::getId, Questionnaire::getName,
                                        Questionnaire::getStatus, Questionnaire::getSortNo)
                                .orderByAsc(Questionnaire::getSortNo)
                                .orderByAsc(Questionnaire::getId))
                .stream().map(row -> {
                    QuestionnaireBriefDTO dto = new QuestionnaireBriefDTO();
                    dto.setId(row.getId());
                    dto.setName(row.getName());
                    dto.setStatus(row.getStatus());
                    dto.setSortNo(row.getSortNo());
                    return dto;
                }).toList();
    }

}

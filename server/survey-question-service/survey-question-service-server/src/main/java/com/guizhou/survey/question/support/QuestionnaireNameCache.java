package com.guizhou.survey.question.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.RedisKeys;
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

    private static final String KEY_PREFIX = "survey:question:names:";
    private static final TypeReference<List<QuestionnaireBriefDTO>> TYPE = new TypeReference<>() { };

    private final QuestionnaireMapper questionnaireMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public List<QuestionnaireBriefDTO> names(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<QuestionnaireBriefDTO> all = readAll();
        Set<Integer> requested = ids.stream().filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return all.stream().filter(item -> requested.contains(item.getId())).toList();
    }

    private List<QuestionnaireBriefDTO> readAll() {
        String key = KEY_PREFIX + version();
        try {
            String json = redis.opsForValue().get(key);
            if (json != null) {
                return objectMapper.readValue(json, TYPE);
            }
        } catch (Exception e) {
            log.warn("问卷名称缓存读取失败，回源数据库", e);
        }
        List<QuestionnaireBriefDTO> rows = questionnaireMapper.selectList(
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
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(rows));
        } catch (Exception e) {
            log.warn("问卷名称缓存写入失败", e);
        }
        return rows;
    }

    private String version() {
        try {
            String value = redis.opsForValue().get(RedisKeys.QUESTIONNAIRE_CATALOG_VERSION);
            if (value != null) {
                return value;
            }
            Boolean created = redis.opsForValue().setIfAbsent(RedisKeys.QUESTIONNAIRE_CATALOG_VERSION, "0");
            String current = Boolean.TRUE.equals(created) ? "0"
                    : redis.opsForValue().get(RedisKeys.QUESTIONNAIRE_CATALOG_VERSION);
            return current == null ? "0" : current;
        } catch (Exception e) {
            return "unavailable";
        }
    }
}

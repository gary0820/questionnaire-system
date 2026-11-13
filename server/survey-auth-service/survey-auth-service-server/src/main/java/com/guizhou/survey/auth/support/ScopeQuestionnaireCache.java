package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.ScopeQuestionnaireVO;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/** 当前后台账号可查看问卷列表缓存；按机构/RBAC/名单/问卷目录版本失效，不设置 TTL。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScopeQuestionnaireCache {

    private static final String PREFIX = "survey:auth:scope-questionnaires:";
    private static final TypeReference<List<ScopeQuestionnaireVO>> TYPE = new TypeReference<>() { };

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public List<ScopeQuestionnaireVO> get(LoginUser actor) {
        try {
            String json = redis.opsForValue().get(key(actor));
            return json == null ? null : objectMapper.readValue(json, TYPE);
        } catch (Exception e) {
            log.warn("[可查看问卷缓存] 读取失败 orgId={}", actor.getOrgId(), e);
            return null;
        }
    }

    public void put(LoginUser actor, List<ScopeQuestionnaireVO> rows) {
        try {
            redis.opsForValue().set(key(actor), objectMapper.writeValueAsString(
                    rows == null ? List.of() : rows));
        } catch (Exception e) {
            log.warn("[可查看问卷缓存] 写入失败 orgId={}", actor.getOrgId(), e);
        }
    }

    private String key(LoginUser actor) {
        DataScope scope = DataScope.fromCode(actor.getDataScope());
        return PREFIX + version("survey:auth:org-catalog:version") + ":"
                + version("survey:auth:rbac:version") + ":"
                + version(RedisKeys.SCOPED_SUMMARY_GLOBAL_VERSION) + ":"
                + version(RedisKeys.QUESTIONNAIRE_CATALOG_VERSION) + ":"
                + actor.getRoleId() + ":" + actor.getOrgId() + ":"
                + (scope == null ? "invalid" : scope.name());
    }

    private String version(String key) {
        try {
            String value = redis.opsForValue().get(key);
            if (value != null) {
                return value;
            }
            Boolean created = redis.opsForValue().setIfAbsent(key, "0");
            String current = Boolean.TRUE.equals(created) ? "0" : redis.opsForValue().get(key);
            return current == null ? "0" : current;
        } catch (Exception e) {
            return "unavailable";
        }
    }
}

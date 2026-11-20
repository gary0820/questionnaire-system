package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 后台账号可访问学校范围缓存，不设置过期时间。
 *
 * <p>key 同时包含机构目录版本和 RBAC 版本：机构同步、角色数据范围或角色机构授权变化后，
 * 新版本自然 miss，不需要定时任务或全量删 key。登录量再大也只承担一次范围计算。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScopedSchoolCache {

    private static final String PREFIX = "survey:auth:scoped-school:v2:";
    private static final String ORG_VERSION_KEY = "survey:auth:org-catalog:version";
    private static final String RBAC_VERSION_KEY = "survey:auth:rbac:version";
    private static final TypeReference<List<SchoolScopeVO>> TYPE = new TypeReference<>() { };

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public List<SchoolScopeVO> get(LoginUser actor) {
        try {
            String json = redis.opsForValue().get(key(actor));
            return json == null ? null : objectMapper.readValue(json, TYPE);
        } catch (Exception e) {
            log.warn("[学校范围缓存] 读取失败，回源计算 orgId={}", actor.getOrgId(), e);
            return null;
        }
    }

    public void put(LoginUser actor, List<SchoolScopeVO> schools) {
        try {
            redis.opsForValue().set(key(actor), objectMapper.writeValueAsString(
                    schools == null ? List.of() : schools));
        } catch (Exception e) {
            log.warn("[学校范围缓存] 写入失败 orgId={}", actor.getOrgId(), e);
        }
    }

    private String key(LoginUser actor) {
        String orgVersion = version(ORG_VERSION_KEY);
        String rbacVersion = version(RBAC_VERSION_KEY);
        DataScope scope = DataScope.fromCode(actor.getDataScope());
        return PREFIX + orgVersion + ":" + rbacVersion + ":" + actor.getRoleId()
                + ":" + actor.getOrgId() + ":" + (scope == null ? "invalid" : scope.name());
    }

    private String version(String key) {
        try {
            String value = redis.opsForValue().get(key);
            if (value != null) {
                return value;
            }
            Boolean created = redis.opsForValue().setIfAbsent(key, "0");
            String current = created != null && created ? "0" : redis.opsForValue().get(key);
            return current == null ? "0" : current;
        } catch (Exception e) {
            return "unavailable";
        }
    }
}

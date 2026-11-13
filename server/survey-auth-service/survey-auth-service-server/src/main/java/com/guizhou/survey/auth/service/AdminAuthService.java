package com.guizhou.survey.auth.service;

import com.guizhou.survey.auth.api.dto.AdminLoginRequestDTO;
import com.guizhou.survey.auth.api.vo.AdminProfileVO;
import com.guizhou.survey.auth.api.vo.LoginVO;

/**
 * 后台账号（sys_user）的认证。答卷者的认证另有一个 Service，不混在一起。
 */
public interface AdminAuthService {

    /**
     * 后台登录：先读 Redis 账号快照，miss 回查数据库；校验密码后签发 JWT 并写会话。
     *
     * @return token + 身份快照；前端把 token 存 localStorage，其余字段进 Vuex
     */
    LoginVO login(AdminLoginRequestDTO request);

    /** 当前登录者信息，用于刷新页面后恢复身份 */
    AdminProfileVO profile();

    /** 修改本人密码并吊销全部旧会话，完成后需重新登录。 */
    void changePassword(com.guizhou.survey.auth.api.dto.OwnPasswordRequestDTO dto);

    /**
     * 登出：删掉 Redis 会话。
     *
     * <p>必须幂等 —— token 为空、已过期、已被吊销都算成功。
     * 否则用户在过期后点退出会收到一条红色错误，看着像"退不出去"。
     *
     * @param token 从 Authorization 头里摘出来的裸 token，可为 null
     */
    void logout(String token);
}

package com.guizhou.survey.auth.support;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;

/**
 * 写操作权限闸：只有 {@code admin} 能改，{@code viewer} 只读。
 *
 * <p><b>为什么要单独一个类</b>：auth 有四处写入口（答卷者名单、角色字典、
 * 角色×问卷映射、后台账号），每处都要过同一道闸。分散写四遍最容易出的不是漏写，
 * 而是<b>提示语各自漂移</b>、改一处忘三处 —— 这类漏洞不会报错，只会静默放行。
 *
 * <p><b>为什么这是必要的而不是"过度防御"</b>：网关只校验"登录了没"，
 * 不区分 admin / viewer。少了这道闸，一个只读账号点开名单页就能改别人的角色、
 * 甚至把自己的权限提到 admin —— 提权不需要任何漏洞利用，两个正常接口就够。
 *
 * <p>被 {@code /inner/**} 调用的方法不加这道闸：那条链路走内部凭据、
 * 不携带 LoginUser，且全是只读查询。
 */
public final class AdminOnly {

    private AdminOnly() {
    }

    /**
     * 校验当前登录者是 admin，否则抛 {@code FORBIDDEN}。
     *
     * <p>用 {@code UserContext.require()} 而不是 {@code get()}：
     * 走到写接口时一定已经过网关鉴权，拿不到身份属于鉴权链路的 bug，
     * 应当让它直接暴露，而不是当成"没有权限"悄悄放过。
     */
    public static void check() {
        if (!Roles.ADMIN.equals(UserContext.require().getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "只读账号不能修改数据，请联系管理员");
        }
    }
}

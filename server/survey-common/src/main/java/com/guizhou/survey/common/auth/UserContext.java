package com.guizhou.survey.common.auth;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;

/**
 * 当前请求的登录用户（ThreadLocal 存放）。
 *
 * 为什么用 ThreadLocal 而不是把 LoginUser 当参数一路往下传：
 * Spring MVC 同步模型里"一次请求 = 一个线程"，ThreadLocal 天然是请求级的。
 * 否则每个 Service 方法签名都得多一个参数，纯噪音。
 *
 * ⚠️ 用完必须 clear()：Tomcat 线程是复用的，不清理会让下一个请求读到上一个用户的身份。
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    /** 未登录时返回 null，调用方自行判断。 */
    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 确定已登录的场景用它：拿不到就抛 401。 */
    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "未登录");
        }
        return user;
    }

    public static void clear() {
        HOLDER.remove();
    }
}

package com.guizhou.survey.common.auth;

/**
 * 网关与服务之间传递身份用的请求头名。
 *
 * <p>集中在这里的原因：网关写、所有服务读，名字一旦漂移（X-User-Id vs X-UserId）
 * 编译期发现不了，运行时表现为"身份莫名其妙丢了"，且日志里看不出来。
 *
 * <p>为什么整个会话压成一个 Base64 头，而不是 X-User-Id / X-User-Name / X-User-Role 拆开：
 * HTTP 头按 RFC 7230 只保证 ISO-8859-1，而 realName 是中文 ——
 * 直接放头里会被 Tomcat 按单字节解码成乱码。Base64 只含 ASCII，绕开这个坑，
 * 顺带也省掉"每加一个会话字段就要加一个头"的维护成本。
 *
 * <p>⚠️ Base64 只是编码，不是加密。这些头只能在服务互信的内网里传，
 * 网关绝不能把外部请求里已有的同名头透传下去（见 AuthGlobalFilter 的清洗逻辑）。
 */
public final class AuthHeaders {

    /** 原始凭证头，只在网关读，下游服务不解析它 */
    public static final String AUTHORIZATION = "Authorization";

    /** Bearer 方案前缀，登录与登出各用一次 */
    public static final String BEARER_PREFIX = "Bearer ";

    /** 会话快照：Base64(LoginUser 的 JSON)，由网关写入 */
    public static final String USER_INFO = "X-User-Info";

    /** 内部调用凭据：/inner/** 只认这个头 */
    public static final String INTERNAL_TOKEN = "X-Internal-Token";

    /** 内部调用方身份名：与 {@code X-Internal-Token} 成对出现，提供方按它查凭据表 */
    public static final String INTERNAL_CALLER = "X-Internal-Caller";

    private AuthHeaders() {
    }
}

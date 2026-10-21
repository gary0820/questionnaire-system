package com.guizhou.survey.common.auth;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.HashMap;
import java.util.Map;

/**
 * 内部调用凭据配置：{@code survey.inner.*}。
 *
 * <p>不再是全服务共用一个静态 token —— 每个调用方有自己的身份名和凭据，
 * 提供方可以区分"谁在调我"，也能只吊销某一个调用方：
 *
 * <pre>
 * survey:
 *   inner:
 *     caller: report            # 本服务作为调用方时的身份名（只配在会主动调别人的服务上）
 *     tokens:                   # 全部调用方的凭据表，四个业务服务共享这一份（survey-service.yaml）
 *       auth:   &lt;uuid&gt;
 *       exam:   &lt;uuid&gt;
 *       report: &lt;uuid&gt;
 * </pre>
 *
 * <p>调用方发请求时带 {@code X-Internal-Caller: 自己的名字} + {@code X-Internal-Token: tokens.get(caller)}；
 * 提供方用这两个头反查本表校验。吊销某个调用方 = 从表里删掉它的条目（Nacos 热更新），
 * 不用像共享 token 那样四个服务同时换。
 */
@Data
@ConfigurationProperties(prefix = "survey.inner")
public class InnerAuthProperties {

    /** 本服务作为调用方时对外的身份名；纯提供方（如 question）不配 */
    private String caller;

    /** 调用方名 → 凭据。提供方校验 inbound、调用方取自己的 outbound token，都用这一张表 */
    private Map<String, String> tokens = new HashMap<>();
}

package com.guizhou.survey.question.api.client;

import com.guizhou.survey.common.feign.AbstractFallbackFactory;

/** 复用公共Result降级，不手写Feign实现或吞掉错误。@author question @since 2026-10-31 */
public class QuestionClientFallbackFactory extends AbstractFallbackFactory<QuestionClient> {
    /** 降级代理使用当前客户端类型。 */
    public QuestionClientFallbackFactory() {
        super(QuestionClient.class);
    }
}

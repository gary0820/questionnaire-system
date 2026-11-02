package com.guizhou.survey.question.domain;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 规则动作白名单。@author question @since 2026-10-31 */
@Getter
@RequiredArgsConstructor
public enum RuleAction {
    /** 命中显示，否则隐藏。 */
    SHOW(1),
    /** 命中隐藏，否则显示。 */
    HIDE(2),
    /** 命中必答，否则选答。 */
    REQUIRED(3),
    /** 命中选答，否则必答。 */
    OPTIONAL(4);

    /** 数据库存储值。 */
    private final Integer code;

    /** 取得动作或拒绝非法存量值。 */
    public static RuleAction from(Integer code) {
        for (RuleAction action : values()) {
            if (action.code.equals(code)) {
                return action;
            }
        }
        throw new BizException(ResultCode.BIZ_ERROR, "规则动作必须为1至4");
    }
}

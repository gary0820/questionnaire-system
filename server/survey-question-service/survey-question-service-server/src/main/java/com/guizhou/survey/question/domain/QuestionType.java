package com.guizhou.survey.question.domain;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 六题型白名单，不接受任意字符串类型。@author question @since 2026-10-31 */
@Getter
@RequiredArgsConstructor
public enum QuestionType {
    /** 单选。 */
    SINGLE(1),
    /** 多选。 */
    MULTIPLE(2),
    /** 量表。 */
    SCALE(3),
    /** 文本填空。 */
    TEXT(4),
    /** 矩阵单选。 */
    MATRIX(5),
    /** 注意力检测。 */
    ATTENTION(6),
    /** 一题多个填空。 */
    MULTI_INPUT(7),
    /** 多选及选项附填。 */
    MULTIPLE_INPUT(8),
    /** 单选及数量。 */
    SINGLE_NUMBER(9);

    /** 数据库存储值。 */
    private final Integer code;

    /** 从存储值取题型，兼顾发布时对存量数据的检查。 */
    public static QuestionType from(Integer code) {
        for (QuestionType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        throw new BizException(ResultCode.BIZ_ERROR, "题型必须为1至6");
    }
}

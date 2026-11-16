/**
 * 题型常量 —— 前后端唯一的题型口径
 *
 * 数值必须和数据库 question.q_type 完全一致（sql/schema.sql 的列注释）：
 *   1 单选 / 2 多选 / 3 量表 / 4 填空 / 5 矩阵 / 6 注意力检测 /
 *   7 多项填空 / 8 多选填空 / 9 单选加数量
 *
 * 为什么不用枚举类：Vue2 模板里 {@link Q_TYPE.SINGLE} 写不进 :is 的属性值，
 * 而且这层只是「后端数字 → 前端组件」的翻译表，用普通对象最省事。
 */

export const Q_TYPE = {
  SINGLE: 1,
  MULTIPLE: 2,
  SCALE: 3,
  TEXT: 4,
  MATRIX: 5,
  ATTENTION: 6,
  MULTI_INPUT: 7,
  MULTIPLE_INPUT: 8,
  SINGLE_NUMBER: 9
}

/** 题型中文名（后台题库列表、题目编辑器下拉共用） */
export const Q_TYPE_LABEL = {
  1: '单选题',
  2: '多选题',
  3: '量表题',
  4: '填空题',
  5: '矩阵题',
  6: '注意力检测',
  7: '多项填空',
  8: '多选填空',
  9: '单选加数量'
}

/** 后台「新增题目」下拉可直接 v-for 这个数组 */
export const Q_TYPE_OPTIONS = Object.keys(Q_TYPE_LABEL).map(key => ({
  value: Number(key),
  label: Q_TYPE_LABEL[key]
}))

/**
 * q_type → 组件名。
 *
 * ⚠️ 这里存的是**字符串组件名**，不是组件对象 —— QuestionRenderer 用 <component :is>
 * 渲染时靠它查表，好处是映射表单独可测、可被后台的题型下拉复用。
 * 新增题型只要：① 上面加 Q_TYPE ② 这里加一行 ③ 在 components/ 放一个组件文件。
 */
export const Q_TYPE_COMPONENT = {
  1: 'SingleChoice',
  2: 'MultipleChoice',
  3: 'ScaleQuestion',
  4: 'TextQuestion',
  5: 'MatrixQuestion',
  6: 'AttentionCheck',
  7: 'MultiInputQuestion',
  8: 'MultipleInputQuestion',
  9: 'SingleNumberQuestion'
}

/** 未知题型的兜底组件：宁可让考生手写，也不能白屏 */
export const FALLBACK_COMPONENT = 'TextQuestion'

/**
 * 「其他」选项的前缀。
 *
 * 选「其他」时答案值存成 "other:用户填的文本"，不新增字段。
 * 代价是后端统计需要按前缀归并（LIKE 'other:%'），这是待确认项 A 的当前默认实现。
 */
export const OTHER_PREFIX = 'other:'

/**
 * 跳转规则的动作（question_rule.action）
 *   1 显示 / 2 隐藏 / 3 必答 / 4 免答
 * 前端规则引擎同时计算显隐和有效必答，后端交卷时重新计算并做最终校验。
 */
export const RULE_ACTION = {
  SHOW: 1,
  HIDE: 2,
  REQUIRED: 3,
  OPTIONAL: 4
}

/** 答案值为「其他」时，取出用户填的文本 */
export function otherText (value) {
  return typeof value === 'string' && value.indexOf(OTHER_PREFIX) === 0
    ? value.slice(OTHER_PREFIX.length)
    : ''
}

/** 判断一个答案值是不是「其他」 */
export function isOtherValue (value) {
  return typeof value === 'string' && value.indexOf(OTHER_PREFIX) === 0
}

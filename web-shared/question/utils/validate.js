/**
 * 答案校验 —— 纯函数，不依赖 Vue / 不弹提示
 *
 * 三条设计原则：
 * 1. **唯一判定源**：答题卡色块、交卷前的未答清单、必答校验，全部走 isAnswered。
 *    各写一套的结果就是"答题卡显示已答、交卷却说没答"这类 bug。
 * 2. **不改数据**：只读入参，返回结果对象。
 * 3. **不弹提示**：什么时候弹、怎么弹由页面决定（改一题弹一次会骚扰考生）。
 */

import { Q_TYPE, OTHER_PREFIX } from '../constants'
import { isRequiredOf } from './question'

function isBlank (v) {
  return v === undefined || v === null || (typeof v === 'string' && v.trim() === '')
}

/**
 * 这道题算不算"已作答"
 *
 * 形态差异是重点：
 *   多选 → 空数组 [] 算未答（不是"答了 0 项"）
 *   矩阵 → 至少选了一行才算答（部分作答也算已答，是否通过由 validateOne 判）
 *   其他项 → "other:" 后面没填字算未答（否则考生点了"其他"不写内容也能过必答）
 */
export function isAnswered (qType, value) {
  switch (Number(qType)) {
    case Q_TYPE.MULTIPLE:
      if (!Array.isArray(value) || value.length === 0) return false
      // 只剩一个空的「其他」也不算答
      return value.some(item => !(typeof item === 'string' &&
        item.indexOf(OTHER_PREFIX) === 0 &&
        item.slice(OTHER_PREFIX.length).trim() === ''))
    case Q_TYPE.MATRIX:
      if (!value || typeof value !== 'object' || Array.isArray(value)) return false
      return Object.keys(value).some(key => !isBlank(value[key]))
    case Q_TYPE.TEXT:
      return typeof value === 'string' && value.trim() !== ''
    default: {
      // 单选 / 量表 / 注意力检测：都是"一个字符串"
      if (typeof value === 'string' && value.indexOf(OTHER_PREFIX) === 0) {
        return value.slice(OTHER_PREFIX.length).trim() !== ''
      }
      return !isBlank(value)
    }
  }
}

/**
 * 单题校验
 * @returns {{ok: boolean, msg: string}}
 */
export function validateOne (question, value) {
  const q = question || {}
  if (!isRequiredOf(q)) return { ok: true, msg: '' }

  if (!isAnswered(q.qType, value)) {
    return { ok: false, msg: q.isRequired ? '本题为必答题' : '本题为必答题' }
  }

  // 矩阵题的"必答"要逐行判：只答一半等于漏答
  if (Number(q.qType) === Q_TYPE.MATRIX) {
    const rows = (q.matrix && q.matrix.rows) || []
    const answeredRows = value && typeof value === 'object' ? value : {}
    const missingRow = rows.find(row => isBlank(answeredRows[row.key]))
    if (missingRow) {
      return { ok: false, msg: '「' + missingRow.label + '」这一行还没有选择' }
    }
  }

  return { ok: true, msg: '' }
}

/**
 * 全卷校验
 * @param questions 归一后的题目数组（顺序即显示顺序）
 * @param answers   { [questionId]: value }
 * @returns {{ ok, missing, errors }}
 *   missing 未答题目数组；errors 带 msg 的明细（[{id, index, title, msg}]）
 */
export function validateAll (questions, answers) {
  const list = questions || []
  const map = answers || {}
  const errors = []

  list.forEach((q, i) => {
    const result = validateOne(q, map[q.id])
    if (!result.ok) {
      errors.push({
        id: q.id,
        index: i + 1,
        qNo: q.qNo,
        title: q.title,
        msg: result.msg
      })
    }
  })

  return {
    ok: errors.length === 0,
    missing: errors.map(e => e.id),
    errors
  }
}

/** 已答题数（进度条、答题卡都用它，避免两处算法不一致） */
export function countAnswered (questions, answers) {
  const map = answers || {}
  return (questions || []).filter(q => isAnswered(q.qType, map[q.id])).length
}

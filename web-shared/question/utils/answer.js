/**
 * 答案存取与提交载荷 —— 纯函数
 *
 * 这里最关键的是 {@link toPayload}：组件的输出 → answer.answers 的 JSON。
 * 形态错了后端统计不会报错，只会算错（多选题错成字符串会整串被当成一个选项），
 * 所以提交前的"归一 + 过滤"必须集中在唯一一处。
 */

import { Q_TYPE, OTHER_PREFIX, otherText } from '../constants'
import { isAnswered } from './validate'

/**
 * 预置答案表：把每道题的 id 都先建成 key（值为 undefined）。
 *
 * 为什么必须预置：Vue2 的响应式靠 defineProperty，对象**新增** key 改不了视图。
 * 如果等考生作答时才 answers[id] = xxx，答题卡色块和进度条不会更新，
 * 表现为"答了但进度不动"。预置之后直接赋值即可，省掉到处 $set。
 */
export function initAnswers (questions) {
  const map = {}
  ;(questions || []).forEach(q => {
    map[q.id] = undefined
  })
  return map
}

/** 取答案（不存在时返回 undefined，不要返回 ''，'' 会被当成"答了空内容"） */
export function getAnswer (answers, qId) {
  const map = answers || {}
  return Object.prototype.hasOwnProperty.call(map, qId) ? map[qId] : undefined
}

/** 清空某题（题目被跳转规则隐藏时用，避免隐藏题的答案被提交上去） */
export function clearAnswer (answers, qId) {
  if (!answers) return
  answers[qId] = undefined
}

/**
 * 单个答案值的形态归一
 *   多选：始终数组，去掉空值
 *   填空：trim（纯空格的答案等于没答）
 *   矩阵：去掉空行
 *   其他项：文本 trim，保留 other: 前缀
 */
export function normalizeValue (qType, raw, question) {
  const type = Number(qType)

  if ([Q_TYPE.MULTI_INPUT, Q_TYPE.MULTIPLE_INPUT, Q_TYPE.SINGLE_NUMBER].indexOf(type) !== -1) {
    const cfg = (question && question.inputCfg) || {}
    const fields = cfg.fields || []
    const convert = (field, value) => field.type === 'text' ? String(value).trim() : Number(value)
    if (type === Q_TYPE.MULTI_INPUT) {
      const result = {}
      fields.forEach(field => {
        const value = raw && raw[field.key]
        if (value !== undefined && value !== null && String(value).trim() !== '') result[field.key] = convert(field, value)
      })
      return result
    }
    if (type === Q_TYPE.MULTIPLE_INPUT) {
      const selected = (raw && raw.selected) || []
      const values = {}
      fields.forEach(field => {
        const value = raw && raw.values && raw.values[field.key]
        if (selected.indexOf(field.key) !== -1 && value !== undefined && value !== null && String(value).trim() !== '') {
          values[field.key] = convert(field, value)
        }
      })
      return { selected, values }
    }
    return { selected: raw.selected, quantity: convert(fields[0], raw.quantity) }
  }

  if (type === Q_TYPE.MULTIPLE) {
    if (!Array.isArray(raw)) return []
    return raw
      .map(item => (typeof item === 'string' ? normalizeScalar(item) : item))
      .filter(item => item !== '')
  }

  if (type === Q_TYPE.MATRIX) {
    if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return {}
    const out = {}
    Object.keys(raw).forEach(rowKey => {
      if (raw[rowKey] !== undefined && raw[rowKey] !== null && String(raw[rowKey]).trim() !== '') {
        out[rowKey] = String(raw[rowKey])
      }
    })
    return out
  }

  if (type === Q_TYPE.TEXT) {
    return typeof raw === 'string' ? raw.trim() : String(raw === null || raw === undefined ? '' : raw).trim()
  }

  return normalizeScalar(raw)
}

/** 单选/量表/注意力的归一：字符串 + 其他项 trim */
function normalizeScalar (raw) {
  if (raw === undefined || raw === null) return ''
  const str = String(raw)
  if (str.indexOf(OTHER_PREFIX) === 0) {
    return OTHER_PREFIX + otherText(str).trim()
  }
  return str
}

/**
 * 转提交载荷（POST /api/exam/submit 的 answers 字段）
 *
 * 两条铁律：
 * 1. **未作答的题不产生条目** —— 不写 {"questionId":11,"value":null} 这种占位，
 *    否则后端 JSON_TABLE 会多出一堆 NULL 行，统计分母被污染。
 * 2. **questionId 是 question.id（数字/UUID 字符串），不是题号 q_no**。
 *
 * @returns {Array<{questionId: string|number, value: *}>}
 */
export function toPayload (questions, answers) {
  const map = answers || {}
  const payload = []

  ;(questions || []).forEach(q => {
    const raw = getAnswer(map, q.id)
    if (!isAnswered(q.qType, raw)) return
    payload.push({
      questionId: /^\d+$/.test(String(q.id)) ? Number(q.id) : q.id,
      value: normalizeValue(q.qType, raw, q)
    })
  })

  return payload
}

/**
 * 反向：把后端回传的 answers JSON 还原成 {questionId: value} 映射
 * 后台「答卷详情」回显用。此时题目 id 与 answer 里的 questionId 都是同一套 id。
 */
export function fromPayload (payload) {
  const map = {}
  ;(payload || []).forEach(item => {
    if (!item || item.questionId === undefined) return
    map[String(item.questionId)] = item.value
  })
  return map
}

/** 本地草稿的存取（刷新不丢答案）。key 带上问卷 id，避免换卷串答案 */
export const DRAFT_KEY_PREFIX = 'exam_draft_'

export function saveDraft (questionnaireId, payload) {
  try {
    window.localStorage.setItem(DRAFT_KEY_PREFIX + questionnaireId, JSON.stringify({
      at: Date.now(),
      payload
    }))
  } catch (e) {
    // 隐身模式/配额满：草稿是增强功能，失败不打断答题
  }
}

export function loadDraft (questionnaireId) {
  try {
    const raw = window.localStorage.getItem(DRAFT_KEY_PREFIX + questionnaireId)
    if (!raw) return null
    const parsed = JSON.parse(raw)
    return parsed && Array.isArray(parsed.payload) ? parsed.payload : null
  } catch (e) {
    return null
  }
}

export function clearDraft (questionnaireId) {
  try {
    window.localStorage.removeItem(DRAFT_KEY_PREFIX + questionnaireId)
  } catch (e) {
    // 同上，忽略
  }
}

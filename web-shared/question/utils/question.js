/**
 * 题目形态归一 —— 把后端的 QuestionVO 收拾成组件能直接吃的形状
 *
 * 为什么需要这一层（不是"过度防御"）：
 * 题库服务由别人实现，QuestionVO 的字段名和 JSON 列的序列化方式还没最终冻结
 * （options 可能是数组也可能是 JSON 字符串，is_required 可能是 1/0 也可能是 boolean，
 *   q_type 可能序列化成 qType 也可能叫 type）。
 * 与其让 6 个题型组件各自写兼容代码，不如在入口处归一一次 ——
 * **约定一变只改这一个文件，组件一行不动**。
 * 等 question 服务的 VO 定稿后，这个文件可以瘦身成纯字段改名。
 */

export function parseJson (raw, fallback) {
  if (raw === null || raw === undefined || raw === '') return fallback
  if (typeof raw !== 'string') return raw
  try {
    return JSON.parse(raw)
  } catch (e) {
    // JSON 列脏数据不该让整页白屏，退化成空值
    return fallback
  }
}

/**
 * 选项归一：统一成 [{ key, label, score, isOther }]
 * key 一律转字符串 —— 与 answer.answers 里 value 的形态保持一致（多选题尤其）
 */
export function normalizeOptions (raw) {
  const list = parseJson(raw, [])
  if (!Array.isArray(list)) return []
  return list.map((item, i) => {
    if (typeof item !== 'object' || item === null) {
      // 允许后端只下发 ["选项一","选项二"] 这种简写
      return { key: String.fromCharCode(65 + i), label: String(item), score: null, isOther: false }
    }
    const key = item.key !== undefined ? item.key : item.value
    return {
      key: key === undefined || key === null ? String.fromCharCode(65 + i) : String(key),
      label: item.label !== undefined && item.label !== null ? String(item.label) : String(key),
      score: item.score === undefined ? null : item.score,
      isOther: Number(item.is_other !== undefined ? item.is_other : item.isOther) === 1
    }
  })
}

/**
 * 矩阵题行列归一：统一成 { rows: [{key,label}], cols: [{key,label}] }
 * 允许后端下发 ["行一","行二"] 或 [{key:'r1',label:'行一'}]
 */
function normalizeAxis (raw) {
  const list = parseJson(raw, [])
  if (!Array.isArray(list)) return []
  return list.map((item, i) => {
    if (typeof item !== 'object' || item === null) {
      return { key: 'r' + (i + 1), label: String(item) }
    }
    const key = item.key !== undefined ? item.key : item.value
    return {
      key: key === undefined || key === null ? 'r' + (i + 1) : String(key),
      label: item.label !== undefined && item.label !== null ? String(item.label) : String(key)
    }
  })
}

export function normalizeMatrix (raw) {
  const cfg = parseJson(raw, {}) || {}
  return {
    rows: normalizeAxis(cfg.rows),
    cols: normalizeAxis(cfg.cols)
  }
}

/** 必答判断：is_required 可能是 1/0、true/false、"1" */
export function isRequiredOf (q) {
  if (!q) return false
  const v = q.isRequired !== undefined ? q.isRequired : q.is_required
  return Number(v) === 1 || v === true
}

/**
 * 归一入口。返回值只含组件真正用到的字段，多给的字段一律不往下传 ——
 * 组件 props 收得越窄，跨端（答卷/后台）复用越安全。
 */
export function normalizeQuestion (q) {
  if (!q) return null
  const source = q
  const qType = Number(
    source.qType !== undefined ? source.qType : (source.q_type !== undefined ? source.q_type : source.type)
  )
  const matrix = normalizeMatrix(source.matrixCfg !== undefined
    ? source.matrixCfg
    : (source.matrix_cfg !== undefined ? source.matrix_cfg : source.matrix))
  return {
    id: source.id === undefined || source.id === null ? '' : String(source.id),
    qNo: source.qNo !== undefined ? source.qNo : (source.q_no || ''),
    section: source.section || '',
    title: source.title || '',
    qType: isNaN(qType) ? 4 : qType,
    options: normalizeOptions(source.options),
    matrix,
    inputCfg: parseJson(source.inputCfg !== undefined ? source.inputCfg : source.input_cfg, null),
    isRequired: isRequiredOf(source),
    scoreType: source.scoreType !== undefined ? source.scoreType : (source.score_type || ''),
    orderNo: Number(source.orderNo !== undefined ? source.orderNo : source.order_no) || 0
  }
}

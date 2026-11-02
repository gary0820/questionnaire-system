/** question v1 契约的表单白名单/快速提示；服务端校验仍是最终边界。保持纯函数便于自测。 */
const CHOICE_TYPES = [1, 2, 3, 6]
const KEY_PATTERN = /^[A-Za-z0-9_-]{1,64}$/

function requireValue (condition, message) {
  if (!condition) throw new Error(message)
}

function integer (value, min, max, message) {
  requireValue(Number.isInteger(value) && value >= min && value <= max, message)
  return value
}

function nullableText (value) {
  return value === null || value === undefined || String(value).trim() === '' ? null : String(value).trim()
}

function items (values, label) {
  const keys = new Set()
  return values.map(item => {
    requireValue(item && typeof item.key === 'string' && KEY_PATTERN.test(item.key), label + ' key 不合法')
    requireValue(!keys.has(item.key), label + ' key 不能重复')
    keys.add(item.key)
    const text = nullableText(item.label)
    requireValue(text && text.length <= 600, label + '文本须为 1 至 600 字符')
    return { key: item.key, label: text }
  })
}

export function nextOptionKey (options) {
  const used = new Set(options.map(item => item.key))
  let index = 0
  let key
  do {
    const round = Math.floor(index / 26)
    key = String.fromCharCode(65 + index % 26) + (round ? String(round) : '')
    index++
  } while (used.has(key))
  return key
}

export function nextAxisKey (axis, prefix) {
  const used = new Set(axis.map(item => item.key))
  let index = 1
  while (used.has(prefix + index)) index++
  return prefix + index
}

export function changeQuestionType (question, qType) {
  const next = { ...question, qType, options: [], matrixCfg: null, scoreType: null }
  if (CHOICE_TYPES.includes(qType)) {
    next.options = ['A', 'B'].map(key => ({ key, label: '', score: null, isOther: false }))
  }
  if (qType === 3) {
    next.scoreType = 'positive'
    next.options = [1, 2, 3, 4, 5].map(n => ({ key: String(n), label: String(n), score: n, isOther: false }))
  }
  if (qType === 5) {
    next.matrixCfg = {
      rows: [{ key: 'r1', label: '' }],
      cols: [{ key: 'c1', label: '' }, { key: 'c2', label: '' }]
    }
  }
  if (qType === 6) {
    next.scoreType = 'attention'
    next.options[0].score = 0
    next.options[1].score = 1
  }
  return next
}

export function emptyQuestion (questionnaireId, orderNo) {
  return changeQuestionType({
    id: null, questionnaireId, orderNo, qNo: '', section: '', title: '', isRequired: 1
  }, 1)
}

export function questionnaireRequest (form, isEdit) {
  const name = nullableText(form.name)
  requireValue(name && name.length <= 120, '问卷名称须为 1 至 120 字符')
  const request = {
    name,
    allowMultiple: integer(form.allowMultiple, 0, 1, '提交次数策略不合法'),
    sortNo: integer(form.sortNo, 0, 2147483647, '问卷排序号须为非负整数')
  }
  if (isEdit) request.status = integer(form.status, 0, 2, '问卷状态不合法')
  return request
}

export function questionRequest (form) {
  const qType = integer(form.qType, 1, 6, '请选择有效题型')
  const title = nullableText(form.title)
  requireValue(title && title.length <= 600, '题干须为 1 至 600 字符')
  const qNo = nullableText(form.qNo)
  const section = nullableText(form.section)
  requireValue(!qNo || qNo.length <= 24, '题号不能超过 24 字符')
  requireValue(!section || section.length <= 120, '所属部分不能超过 120 字符')
  const scoreType = nullableText(form.scoreType)
  requireValue(scoreType === null || ['positive', 'negative', 'attention'].includes(scoreType), '计分方向不合法')
  const sourceOptions = form.options || []
  const options = items(sourceOptions, '选项').map((item, index) => {
    const source = sourceOptions[index]
    const score = source.score === undefined || source.score === '' ? null : source.score
    requireValue(score === null || (typeof score === 'number' && Number.isFinite(score)), '选项分值须为数字或留空')
    requireValue(typeof source.isOther === 'boolean', '其他选项标记不合法')
    return { ...item, score, isOther: source.isOther }
  })
  if (CHOICE_TYPES.includes(qType)) requireValue(options.length >= 2, '选择类题目至少需要两个选项')
  else requireValue(options.length === 0 && scoreType === null, '填空或矩阵题不能配置选项和计分方向')
  const others = options.filter(item => item.isOther).length
  requireValue(others <= 1 && (!others || [1, 2].includes(qType)), '只有单选/多选允许一个其他选项')
  if (qType === 6) {
    requireValue(scoreType === 'attention' && options.every(item => item.score === 0 || item.score === 1) &&
      options.filter(item => item.score === 1).length === 1, '注意力题仅一个选项得 1 分，其余为 0 分')
  } else {
    requireValue(scoreType !== 'attention', '只有注意力题可使用 attention 计分')
    requireValue(scoreType !== null || options.every(item => item.score === null), '不计分时请清空选项分值')
    requireValue(scoreType === null || options.every(item => item.isOther || item.score !== null), '计分题的普通选项必须填写分值')
  }
  let matrixCfg = null
  if (qType === 5) {
    const matrix = form.matrixCfg || { rows: [], cols: [] }
    requireValue(matrix.rows.length >= 1 && matrix.cols.length >= 2, '矩阵至少需要一行、两列')
    matrixCfg = { rows: items(matrix.rows, '矩阵行'), cols: items(matrix.cols, '矩阵列') }
  }
  return {
    questionnaireId: integer(form.questionnaireId, 1, 2147483647, '请选择问卷'),
    orderNo: integer(form.orderNo, 1, 2147483647, '题目顺序须为正整数'),
    qNo, section, title, qType,
    isRequired: integer(form.isRequired, 0, 1, '必答状态不合法'),
    scoreType, options, matrixCfg
  }
}

export function ruleRequest (form, questions, rules) {
  const source = questions.find(item => item.id === form.sourceQuestionId)
  const target = questions.find(item => item.id === form.targetQuestionId)
  requireValue(source && target, '请选择当前问卷中的源题和目标题')
  requireValue(source.questionnaireId === target.questionnaireId && source.orderNo < target.orderNo,
    '源题必须属于同一问卷，且排在目标题之前')
  requireValue(!rules.some(item => item.id !== form.id && item.targetQuestionId === target.id), '同一目标题最多由一条规则控制')
  const raw = nullableText(form.triggerValue)
  const triggerValue = raw === null ? null : [...new Set(raw.split(',').map(key => key.trim()).filter(Boolean))].join(',')
  requireValue(triggerValue === null || (triggerValue.length > 0 && triggerValue.length <= 200), '触发值不合法或超过 200 字符')
  if (triggerValue !== null) {
    requireValue(CHOICE_TYPES.includes(source.qType), '填空/矩阵源题只能使用任意有效作答触发')
    const keys = new Set((source.options || []).map(item => item.key))
    requireValue(triggerValue.split(',').every(key => keys.has(key)), '触发值包含源题不存在的选项 key')
  }
  return {
    sourceQuestionId: source.id,
    triggerValue,
    targetQuestionId: target.id,
    action: integer(form.action, 1, 4, '请选择规则动作')
  }
}

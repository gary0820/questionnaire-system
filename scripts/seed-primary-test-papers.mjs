/** 为小学学生的两套卷追加六题型测试题，并通过本机开发环境的业务接口发布。 */
import assert from 'node:assert/strict'

const base = (process.env.SURVEY_API_BASE || 'http://localhost:8090/api').replace(/\/$/, '')
assert(['localhost', '127.0.0.1', '[::1]'].includes(new URL(base).hostname), '仅允许本机开发环境')
const password = process.env.SURVEY_ADMIN_PASSWORD
assert(password, '请通过 SURVEY_ADMIN_PASSWORD 提供本机管理员密码')

const option = (key, label, score = null) => ({ key, label, score, isOther: false })
const choices = labels => labels.map((label, index) => option(String.fromCharCode(65 + index), label))
const scale = labels => labels.map((label, index) => option(String.fromCharCode(65 + index), label, index + 1))
const definitions = [
  {
    id: 1, name: '小学学生问卷',
    questions: [
      { title: '你目前就读哪个年级？', qType: 1, options: choices(['四年级', '五年级', '六年级']) },
      { title: '你喜欢哪些学习活动？（可多选）', qType: 2, options: choices(['阅读', '小组讨论', '科学实验', '绘画']) },
      { title: '我能按时完成学习任务。', qType: 3, scoreType: 'positive', options: scale(['从不', '偶尔', '经常', '总是']) },
      { title: '请写下一项你喜欢的校园活动。（选答）', qType: 4, isRequired: 0, options: [] },
      { title: '请评价以下校园体验。', qType: 5, options: [], matrixCfg: {
        rows: [{ key: 'r1', label: '课堂学习' }, { key: 'r2', label: '课间活动' }],
        cols: [{ key: 'A', label: '不满意' }, { key: 'B', label: '一般' }, { key: 'C', label: '满意' }]
      } },
      { title: '为确认你已阅读题目，请选择“我已认真阅读”。', qType: 6, scoreType: 'attention',
        options: [option('A', '我已认真阅读', 1), option('B', '其他选项', 0)] }
    ]
  },
  {
    id: 2, name: '小学体育与心理问卷',
    questions: [
      { title: '过去一周，你有几天参加了课外体育活动？', qType: 1, options: choices(['0天', '1—2天', '3—4天', '5—7天']) },
      { title: '你喜欢哪些体育活动？（可多选）', qType: 2, options: choices(['跑步', '跳绳', '球类运动', '体操']) },
      { title: '参加体育活动后，我感到心情愉快。', qType: 3, scoreType: 'positive', options: scale(['从不', '偶尔', '经常', '总是']) },
      { title: '请写下一种你放松心情的方法。（选答）', qType: 4, isRequired: 0, options: [] },
      { title: '请评价以下感受出现的频率。', qType: 5, options: [], matrixCfg: {
        rows: [{ key: 'r1', label: '愿意参加集体活动' }, { key: 'r2', label: '遇到困难时愿意寻求帮助' }],
        cols: [{ key: 'A', label: '很少' }, { key: 'B', label: '有时' }, { key: 'C', label: '经常' }]
      } },
      { title: '为确认你已阅读题目，请选择“我已认真阅读”。', qType: 6, scoreType: 'attention',
        options: [option('A', '我已认真阅读', 1), option('B', '其他选项', 0)] }
    ]
  }
].map(paper => ({ ...paper, questions: paper.questions.map((question, index) => ({
  questionnaireId: paper.id, orderNo: index + 1, qNo: `TEST-${paper.id}-${index + 1}`,
  section: '本地联调测试（非正式监测题目）', isRequired: 1, scoreType: null, matrixCfg: null,
  ...question, title: `【测试题】${question.title}`
})) }))

async function api (method, path, token, body) {
  const response = await fetch(base + path, {
    method, signal: AbortSignal.timeout(30000),
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    ...(body === undefined ? {} : { body: JSON.stringify(body) })
  })
  assert(response.ok, `${method} ${path}: HTTP ${response.status}`)
  const result = await response.json()
  assert.equal(result.code, 0, `${method} ${path}: ${result.message}`)
  return result.data
}

let token
try {
  token = (await api('POST', '/auth/login', null, {
    username: process.env.SURVEY_ADMIN_USERNAME || 'admin', password
  })).token
  assert(token, '登录接口未返回 token')
  const questionnaires = await api('GET', '/questionnaire/list', token)
  // 核对问卷及同名测试题，保留已有题目；允许中断后继续补齐。
  const existing = new Map()
  for (const paper of definitions) {
    assert.equal(questionnaires.find(row => row.id === paper.id)?.name, paper.name, `问卷 ${paper.id} 名称不匹配`)
    const rows = await api('GET', `/question/list?questionnaireId=${paper.id}`, token)
    for (const expected of paper.questions) {
      const matches = rows.filter(row => row.qNo === expected.qNo)
      assert(matches.length <= 1, `问卷 ${paper.id} 测试题号 ${expected.qNo} 重复`)
      if (matches.length === 0) continue
      const row = matches[0]
      for (const field of ['title', 'qType', 'section', 'isRequired', 'scoreType', 'options', 'matrixCfg']) {
        assert.deepEqual(row[field] ?? null, expected[field] ?? null,
          `问卷 ${paper.id} 的 ${expected.qNo} 配置不一致：${field}`)
      }
    }
    existing.set(paper.id, rows)
  }
  for (const paper of definitions) {
    let nextOrder = Math.max(0, ...existing.get(paper.id).map(row => row.orderNo)) + 1
    for (const question of paper.questions) {
      if (existing.get(paper.id).some(row => row.qNo === question.qNo)) continue
      const id = await api('POST', '/question', token, { ...question, orderNo: nextOrder++ })
      console.log(`已录入 ${question.qNo}，题目 ID=${id}`)
    }
    await api('POST', `/questionnaire/${paper.id}/publish`, token)
    const rows = await api('GET', `/question/list?questionnaireId=${paper.id}`, token)
    assert(paper.questions.every(question => rows.some(row => row.qNo === question.qNo)), '测试题未全部录入')
    console.log(`已发布 ${paper.id} ${paper.name}，共 ${rows.length} 道题，其中测试题 6 道`)
  }
} finally {
  if (token) await api('POST', '/auth/logout', token)
}

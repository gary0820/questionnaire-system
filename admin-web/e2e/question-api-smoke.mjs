/** 本地管理端代理 → 网关 JWT → question 的真实读写验证，仅创建/清理自己的临时卷。 */
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { randomUUID } from 'node:crypto'
import { questionRequest, questionnaireRequest, ruleRequest } from '../src/utils/questionContract.mjs'

const base = (process.env.QUESTION_ADMIN_URL || 'http://127.0.0.1:8091').replace(/\/$/, '')
assert(['127.0.0.1', 'localhost'].includes(new URL(base).hostname), '仅允许本机测试，不对公网运行')
const fixture = JSON.parse(readFileSync(new URL('../../docs/question/questionnaire-sample.json', import.meta.url), 'utf8'))
let token
let id
let checks = 0

async function api (method, path, body, expected = 0, authenticated = true) {
  const response = await fetch(base + '/api' + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(authenticated && token ? { Authorization: 'Bearer ' + token } : {}) },
    ...(body === undefined ? {} : { body: JSON.stringify(body) })
  })
  assert.equal(response.status, 200, method + ' ' + path)
  const result = await response.json()
  assert.equal(result.code, expected, method + ' ' + path + ': ' + result.message)
  return result.data
}

function pass (message) {
  checks++
  console.log('PASS: ' + message)
}

try {
  await api('GET', '/questionnaire/list', undefined, 401, false)
  const login = await api('POST', '/auth/login', {
    username: process.env.QUESTION_ADMIN_USERNAME || 'admin',
    password: process.env.QUESTION_ADMIN_PASSWORD || '242200211999'
  }, 0, false)
  token = login.token
  await api('GET', '/auth/me')
  pass('真实账号登录、JWT/Redis 会话和未登录拦截')

  const name = 'question-admin-smoke-' + randomUUID().slice(0, 8)
  id = await api('POST', '/questionnaire', questionnaireRequest({ name, allowMultiple: 1, sortNo: 9000 }, false))
  assert((await api('GET', '/questionnaire/list')).some(item => item.id === id && item.status === 0))
  await api('POST', '/questionnaire/' + id + '/publish', undefined, 1000)
  pass('创建/列表/空卷发布拒绝')

  const ids = new Map()
  for (const question of fixture.questions) {
    ids.set(question.id, await api('POST', '/question', questionRequest({ ...question, questionnaireId: id })))
  }
  let questions = await api('GET', '/question/list?questionnaireId=' + id)
  assert.deepEqual(questions.map(item => item.qType), [1, 2, 3, 4, 5, 6])
  assert.equal((await api('GET', '/questionnaire/list')).find(item => item.id === id).qnCount, 6)
  pass('六题型使用前端白名单请求真实入库并回显')

  const first = fixture.rules[0]
  const form = { id: null, sourceQuestionId: ids.get(first.sourceQuestionId), targetQuestionId: ids.get(first.targetQuestionId), triggerValue: first.triggerValue, action: first.action }
  const ruleId = await api('POST', '/rule', ruleRequest(form, questions, []))
  assert.equal((await api('GET', '/rule/list?questionnaireId=' + id)).length, 1)
  await api('PUT', '/rule/' + ruleId, ruleRequest({ ...form, id: ruleId, action: 2 }, questions, []))
  await api('POST', '/questionnaire/' + id + '/publish')
  assert.equal((await api('GET', '/questionnaire/list')).find(item => item.id === id).status, 1)
  pass('规则路由经网关生效，规则新增/查询/编辑及整卷发布')

  const text = questions.find(item => item.qType === 4)
  await api('PUT', '/question/' + text.id, questionRequest({ ...text, title: '编辑后真实回显的题干', qNo: '', section: '' }))
  questions = await api('GET', '/question/list?questionnaireId=' + id)
  assert.equal(questions.find(item => item.id === text.id).qNo, null)
  assert.equal((await api('GET', '/questionnaire/list')).find(item => item.id === id).status, 0)
  await api('DELETE', '/rule/' + ruleId)
  assert.deepEqual(await api('GET', '/rule/list?questionnaireId=' + id), [])
  pass('题目编辑/字段清空/回草稿和规则物理删除')

  await api('DELETE', '/question/' + text.id)
  assert.equal((await api('GET', '/question/list?questionnaireId=' + id)).length, 5)
  await api('PUT', '/questionnaire/' + id, questionnaireRequest({ name: name + '-edited', allowMultiple: 0, sortNo: 9001, status: 2 }, true))
  assert.equal((await api('GET', '/questionnaire/list')).find(item => item.id === id).status, 2)
  pass('题目删除/问卷编辑归档')
} finally {
  if (id) {
    await api('DELETE', '/questionnaire/' + id)
    assert(!(await api('GET', '/questionnaire/list')).some(item => item.id === id))
    pass('临时问卷及关联数据已清理，原问卷不修改')
  }
  if (token) await api('POST', '/auth/logout')
}
console.log(`Completed: ${checks} local proxy/gateway scenarios.`)

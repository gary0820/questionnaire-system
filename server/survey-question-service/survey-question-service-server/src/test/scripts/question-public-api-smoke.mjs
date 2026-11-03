/** 本机隔离网关/JWT/Redis/真实question联调；仅使用临时测试RSA密钥和自建短期会话，不登录或修改auth账号。 */
import assert from 'node:assert/strict'
import { createPrivateKey, randomUUID, sign } from 'node:crypto'
import { readFileSync } from 'node:fs'
import { createConnection } from 'node:net'

const base = (process.env.QUESTION_PUBLIC_BASE_URL || 'http://127.0.0.1:18190').replace(/\/$/, '')
assert(['127.0.0.1', 'localhost'].includes(new URL(base).hostname), '仅允许本机隔离验证，不可对公网运行')
assert.equal(process.env.QUESTION_ALLOW_TEST_SESSIONS, '1', '需显式允许创建隔离测试会话')
assert(process.env.QUESTION_TEST_JWT_PRIVATE_KEY_BASE64, '需注入临时测试RSA私钥，对应公钥仅配置在隔离网关实例')
const key = createPrivateKey(Buffer.from(process.env.QUESTION_TEST_JWT_PRIVATE_KEY_BASE64, 'base64'))
const fixture = JSON.parse(readFileSync(new URL('../../../../../../docs/question/questionnaire-sample.json', import.meta.url), 'utf8'))
const sessions = new Map()
const questionnaires = new Set()
const ownedQuestionnaires = new Set()
let admin
let checks = 0

function redis (...parts) {
  const values = parts.map(value => Buffer.from(String(value)))
  const payload = Buffer.concat([Buffer.from(`*${values.length}\r\n`), ...values.flatMap(value =>
    [Buffer.from(`$${value.length}\r\n`), value, Buffer.from('\r\n')])])
  return new Promise((resolve, reject) => {
    const socket = createConnection({ host: '127.0.0.1', port: 6379 })
    let buffer = Buffer.alloc(0)
    const finish = (error, value) => { socket.destroy(); error ? reject(error) : resolve(value) }
    socket.setTimeout(5000, () => finish(new Error('Local Redis timed out')))
    socket.on('error', error => finish(error))
    socket.on('connect', () => socket.write(payload))
    socket.on('data', chunk => {
      buffer = Buffer.concat([buffer, chunk])
      const end = buffer.indexOf('\r\n')
      if (end < 0) return
      const marker = String.fromCharCode(buffer[0])
      const line = buffer.subarray(1, end).toString()
      if (marker === '-') return finish(new Error('Local Redis rejected a test command'))
      if (marker === '+') return finish(null, line)
      if (marker === ':') return finish(null, Number(line))
      if (marker === '$') {
        const length = Number(line)
        if (length < 0) return finish(null, null)
        if (buffer.length >= end + 2 + length + 2) finish(null, buffer.subarray(end + 2, end + 2 + length).toString())
      }
    })
  })
}

async function session (role, questionnaireId = null, expired = false) {
  const user = { userId: 9000000001, username: 'question-public-smoke-' + randomUUID(), role, questionnaireId }
  const now = Math.floor(Date.now() / 1000)
  const header = Buffer.from(JSON.stringify({ alg: 'RS256', typ: 'JWT' })).toString('base64url')
  const body = Buffer.from(JSON.stringify({ sub: String(user.userId), username: user.username, role,
    iat: now - 20, exp: now + (expired ? -1 : 600), jti: randomUUID() })).toString('base64url')
  const unsigned = header + '.' + body
  const token = unsigned + '.' + sign('RSA-SHA256', Buffer.from(unsigned), key).toString('base64url')
  sessions.set(token, user)
  await redis('SET', 'survey:token:' + token, JSON.stringify(user), 'EX', 600)
  return token
}

async function select (token, questionnaireId) {
  const user = sessions.get(token)
  user.questionnaireId = questionnaireId
  await redis('SET', 'survey:token:' + token, JSON.stringify(user), 'EX', 600)
}

async function api (method, path, token, body, expected = 0, extraHeaders = {}) {
  const response = await fetch(base + path, {
    method, signal: AbortSignal.timeout(15000),
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}), ...extraHeaders },
    ...(body === undefined ? {} : { body: JSON.stringify(body) })
  })
  assert.equal(response.status, 200, method + ' ' + path)
  const result = await response.json()
  assert.equal(result.code, expected, method + ' ' + path + ': ' + result.message)
  return result.data
}

function pass (message) { checks++; console.log('PASS: ' + message) }

try {
  admin = await session('admin')
  const viewer = await session('viewer')
  const student = await session('examinee')
  const unselected = await session('examinee')
  const create = async suffix => {
    const id = await api('POST', '/api/questionnaire', admin,
      { name: 'question-public-smoke-' + suffix + '-' + randomUUID().slice(0, 8), allowMultiple: 1, sortNo: 9003 })
    questionnaires.add(id)
    ownedQuestionnaires.add(id)
    return id
  }
  const id = await create('main')
  const other = await create('other')
  const path = '/api/question/paper?questionnaireId=' + id
  await select(student, id)
  await api('GET', path, null, undefined, 401)
  await api('GET', path, 'invalid-signature', undefined, 401)
  await api('GET', path, admin, undefined, 403)
  await api('GET', path, viewer, undefined, 403)
  await api('GET', path, unselected, undefined, 1000)
  pass('公开接口仍需有效JWT、Redis会话、答卷者身份及先选卷')

  await api('GET', '/api/question/paper?questionnaireId=' + other, student, undefined, 403)
  const forged = { 'X-User-Info': Buffer.from(JSON.stringify({ role: 'admin', questionnaireId: other })).toString('base64'),
    'X-Internal-Caller': 'exam', 'X-Internal-Token': 'forged-token' }
  await api('GET', '/api/question/paper?questionnaireId=' + other, student, undefined, 403, forged)
  await api('GET', '/api/questionnaire/list', student, undefined, 403, forged)
  pass('改查询ID或伪造身份/内部头不能跨卷读取或升级成管理员')

  for (const query of ['', '?questionnaireId=', '?questionnaireId=0', '?questionnaireId=-1',
    '?questionnaireId=abc', '?questionnaireId=2147483648']) {
    await api('GET', '/api/question/paper' + query, student, undefined, 400)
  }
  await api('GET', path, student, undefined, 1000)
  pass('必填正Integer参数校验与草稿拒绝')

  const expectedQuestions = []
  const ids = new Map()
  for (const question of fixture.questions) {
    const { id: original, ...request } = question
    request.questionnaireId = id
    const questionId = await api('POST', '/api/question', admin, request)
    ids.set(original, questionId)
    expectedQuestions.push({ id: questionId, ...request })
  }
  const { id: ignored, ...sourceRule } = fixture.rules[0]
  const rule = { ...sourceRule, sourceQuestionId: ids.get(sourceRule.sourceQuestionId), targetQuestionId: ids.get(sourceRule.targetQuestionId) }
  const ruleId = await api('POST', '/api/rule', admin, rule)
  await api('POST', '/api/questionnaire/' + id + '/publish', admin)
  let paper = await api('GET', path, student)
  assert.deepEqual(paper.questions, expectedQuestions)
  assert.equal(paper.questionnaire.id, id)
  assert.equal(paper.questionnaire.status, 1)
  assert.equal(paper.questionnaire.allowMultiple, true)
  assert.equal('id' in paper, false)
  assert.deepEqual(paper.rules, [{ id: ruleId, ...rule }])
  pass('发布后返回嵌套questionnaire、boolean策略及完整六题型/规则，字段逐一比对一致')

  await redis('DEL', 'survey:question:paper:' + id)
  assert.deepEqual(await api('GET', path, student), paper)
  const cached = JSON.parse(await redis('GET', 'survey:question:paper:' + id))
  assert.equal(cached.id, id)
  assert.equal(cached.allowMultiple, 1)
  assert.equal('questionnaire' in cached, false)
  assert((await redis('TTL', 'survey:question:paper:' + id)) > 0)
  for (let batch = 0; batch < 8; batch++) {
    const results = await Promise.all(Array.from({ length: 8 }, () => api('GET', path, student)))
    results.forEach(result => assert.deepEqual(result, paper))
  }
  pass('公开接口冷回源、64次热读取一致，Redis内部扁平结构/整数策略/TTL保持不变')

  for (const action of [2, 3, 4]) {
    await api('PUT', '/api/rule/' + ruleId, admin, { ...rule, action })
    await api('GET', path, student, undefined, 1000)
    await api('POST', '/api/questionnaire/' + id + '/publish', admin)
    paper = await api('GET', path, student)
    assert.equal(paper.rules[0].action, action)
  }
  pass('四种动作数据可读取，规则编辑回草稿，重新发布返回新规则（不执行学生页面规则）')

  await select(student, other)
  await api('GET', path, student, undefined, 403)
  await api('GET', '/api/question/paper?questionnaireId=' + other, student, undefined, 1000)
  await select(student, id)
  assert.equal((await api('GET', path, student)).questionnaire.id, id)
  pass('同一JWT以Redis最新已选问卷为准，不相信旧参数或JWT中的旧选卷状态')

  for (const blocked of ['/api/question/list?questionnaireId=' + id, '/api/questionnaire/list', '/api/rule/list?questionnaireId=' + id,
    '/api/question/paper/', '/api/question/paper/extra', '/api/question/paperx']) {
    await api('GET', blocked, student, undefined, 403)
  }
  await api('GET', '/inner/questionnaires/' + id + '/questions', student, undefined, 404)
  for (const method of ['POST', 'PUT', 'DELETE', 'PATCH']) await api(method, path, student, undefined, 403)
  pass('网关只对精确GET路径例外放行，管理接口、内部接口、近似路径和其他方法仍拒绝')

  const metadata = { name: paper.questionnaire.name, allowMultiple: 0, sortNo: 9003, status: 1 }
  await api('PUT', '/api/questionnaire/' + id, admin, metadata)
  await api('GET', path, student, undefined, 1000)
  await api('POST', '/api/questionnaire/' + id + '/publish', admin)
  assert.equal((await api('GET', path, student)).questionnaire.allowMultiple, false)
  await api('PUT', '/api/questionnaire/' + id, admin, { ...metadata, status: 2 })
  await api('GET', path, student, undefined, 1000)
  pass('提交策略变更失效旧缓存，重新发布返回boolean false，归档后禁止取题')

  const revoked = await session('examinee', id)
  await redis('DEL', 'survey:token:' + revoked)
  await api('GET', path, revoked, undefined, 401)
  const expired = await session('examinee', id, true)
  await api('GET', path, expired, undefined, 401)
  pass('有效签名但会话已吊销，或JWT已过期时均拒绝读取')

  await api('DELETE', '/api/questionnaire/' + id, admin)
  questionnaires.delete(id)
  await api('GET', path, student, undefined, 404)
  pass('已选问卷物理删除后返回404，不复活旧发布缓存')
} finally {
  try {
    for (const id of questionnaires) await api('DELETE', '/api/questionnaire/' + id, admin)
  } finally {
    for (const id of ownedQuestionnaires) await redis('DEL', 'survey:question:paper:' + id)
    for (const token of sessions.keys()) await redis('DEL', 'survey:token:' + token)
  }
}
pass('自建临时问卷/题目/规则、缓存标记和短期测试会话已清理，原账号/数据不修改')
console.log(`Completed: ${checks} isolated public paper scenarios. No auth login or student UI was exercised.`)

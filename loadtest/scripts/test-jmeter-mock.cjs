// Single-user functional checks against a loopback stub only. Never sends traffic to the deployed site.
const assert = require('node:assert/strict')
const fs = require('node:fs')
const http = require('node:http')
const os = require('node:os')
const path = require('node:path')
const { spawn } = require('node:child_process')

const root = path.resolve(__dirname, '../..')
const jmeter = process.env.JMETER_BAT || 'C:/Users/lvxianheng/Downloads/apache-jmeter-5.6.3/apache-jmeter-5.6.3/bin/jmeter.bat'
const temp = fs.mkdtempSync(path.join(os.tmpdir(), 'survey-jmeter-mock-'))
const csvPath = path.join(temp, 'students.csv')
const twoStudentsPath = path.join(temp, 'students-two.csv')
const adminPath = path.join(temp, 'admin.csv')
const tokenPath = path.join(temp, 'tokens.csv')
const answersDir = path.join(temp, 'answers')
fs.mkdirSync(answersDir)
fs.writeFileSync(csvPath, 'username,password,questionnaireId\nstudent,"p,äss",123\n')
fs.writeFileSync(twoStudentsPath, 'username,password,questionnaireId\nstudent,"p,äss",123\nstudent2,pass2,123\n')
fs.writeFileSync(adminPath, 'username,password\nadmin,example\n')
fs.writeFileSync(tokenPath, 'username,token,questionnaireId,userId,orgId,roleKey,generatedAt,expiresAt\nadmin,admin-mock,123,2,3,admin,0,9999999999\n')
fs.writeFileSync(path.join(answersDir, '123.json'), JSON.stringify({ answers: [{ questionId: 101, value: 'A' }] }))

function csvRows(text) {
  const rows = []
  let row = [], field = '', quoted = false
  for (let i = 0; i < text.length; i++) {
    const c = text[i]
    if (c === '"') {
      if (quoted && text[i + 1] === '"') { field += '"'; i++ } else quoted = !quoted
    } else if (c === ',' && !quoted) { row.push(field); field = '' }
    else if ((c === '\n' || c === '\r') && !quoted) {
      if (c === '\r' && text[i + 1] === '\n') i++
      row.push(field); field = ''; if (row.some(Boolean)) rows.push(row); row = []
    } else field += c
  }
  if (field || row.length) { row.push(field); rows.push(row) }
  return rows.slice(1).map(row => Object.fromEntries(rows[0].map((key, i) => [key, row[i]])))
}

let scenario = ''
let requests = []
let bodies = []
let loginCount = 0
let submitCount = 0
let serverError = null
const server = http.createServer(async (req, res) => {
  try {
    let raw = ''
    for await (const chunk of req) raw += chunk
    const parsedUrl = new URL(req.url, 'http://127.0.0.1')
    const pathname = parsedUrl.pathname
    requests.push(req.method + ' ' + pathname)
    const respond = (data, status = 200) => { res.writeHead(status, { 'Content-Type': 'application/json' }); res.end(JSON.stringify(data)) }
    if (pathname === '/survey-api/exam/login') {
      assert.equal(req.headers.authorization, undefined)
      const login = JSON.parse(raw)
      const secondStudent = scenario === 'two-students' && login.username === 'student2'
      assert.deepEqual(login, secondStudent ? { username: 'student2', password: 'pass2' } : { username: 'student', password: 'p,äss' })
      loginCount++
      if (scenario === 'retry' && loginCount === 1) return respond({ code: 429 })
      return respond({ code: 0, data: { token: secondStudent ? 'student-mock-2' : 'student-mock', userId: secondStudent ? '987654321098765432' : '123456789012345678' } })
    }
    if (pathname === '/survey-api/auth/login') {
      assert.deepEqual(JSON.parse(raw), { username: 'admin', password: 'example' })
      return respond({ code: 0, data: { token: 'admin-mock' } })
    }
    const student = pathname.startsWith('/survey-api/exam/') && !pathname.startsWith('/survey-api/exam/answer/page') && !pathname.startsWith('/survey-api/exam/answer/unsubmitted') || pathname === '/survey-api/question/paper'
    if (student && scenario === 'two-students') assert.ok(['Bearer student-mock', 'Bearer student-mock-2'].includes(req.headers.authorization))
    else assert.equal(req.headers.authorization, student ? 'Bearer student-mock' : 'Bearer admin-mock')
    if (pathname === '/survey-api/exam/my-questionnaires') {
      if (scenario === 'wrong-paper') return respond({ code: 0, data: [{ questionnaireId: 999, status: 1 }] })
      return respond({ code: 0, data: [{ questionnaireId: 123, status: 1 }] })
    }
    if (pathname === '/survey-api/exam/questionnaire/123') return respond({ code: 0, data: 123 })
    if (pathname === '/survey-api/exam/me') return respond({ code: 0, data: { questionnaireId: 123, userId: req.headers.authorization === 'Bearer student-mock-2' ? '987654321098765432' : '123456789012345678' } })
    if (pathname === '/survey-api/org/questionnaires' && scenario === 'tokens') return respond({ code: 0, data: [{ id: 123, status: 1 }] })
    if (pathname === '/survey-api/question/paper') return respond({ code: 0, data: { questionnaire: { id: 123 }, questions: [{ id: 101 }], rules: [] } })
    if (pathname === '/survey-api/exam/answer/submit') {
      const body = JSON.parse(raw)
      assert.match(body.submissionId, /^[0-9a-f-]{36}$/)
      assert.deepEqual(body.answers, [{ questionId: 101, value: 'A' }])
      bodies.push(body)
      submitCount++
      if (scenario === 'retry' && submitCount === 1) return respond({ code: 503 })
      return respond({ code: 0 })
    }
    if (pathname === '/survey-api/report/dashboard') {
      assert.equal(parsedUrl.searchParams.get('questionnaireId'), '123')
      assert.equal(parsedUrl.searchParams.get('bucket'), 'hour')
    }
    if (pathname === '/survey-api/exam/answer/page') {
      assert.equal(parsedUrl.searchParams.get('questionnaireId'), '123')
      assert.equal(parsedUrl.searchParams.get('page'), '1')
    }
    if (pathname.startsWith('/survey-api/exam/answer/unsubmitted')) {
      assert.equal(parsedUrl.searchParams.get('page'), '1')
      assert.equal(parsedUrl.searchParams.get('size'), '10')
    }
    return respond({ code: 0, data: {} })
  } catch (error) {
    serverError = error
    res.writeHead(500, { 'Content-Type': 'application/json' })
    res.end('{"code":500}')
  }
})

async function runPlan(plan, extra = []) {
  const safeName = plan.replace('.jmx', '') + '-' + scenario
  const jtl = path.join(temp, safeName + '.jtl')
  const log = path.join(temp, safeName + '.log')
  const args = [
    '-n', '-t', path.join(root, 'loadtest/jmeter', plan), '-l', jtl, '-j', log,
    '-Jprotocol=http', '-Jhost=127.0.0.1', '-Jport=' + server.address().port,
    '-Japi_prefix=/survey-api', '-Jthreads=1', '-Jramp_up=1', '-Jinterval_ms=0',
    '-Jstudent_accounts=' + csvPath, '-Jadmin_accounts=' + adminPath, '-Jadmin_tokens=' + tokenPath,
    '-Jgroovy_dir=' + path.join(root, 'loadtest/jmeter/groovy'), '-Janswers_dir=' + answersDir,
    '-Jsample_variables=userId,questionnaireId,submissionId', ...extra
  ]
  if (scenario === 'no-submit') args.push('-e', '-o', path.join(temp, safeName + '-html'))
  const output = await new Promise((resolve, reject) => {
    const child = spawn(process.platform === 'win32' ? 'cmd.exe' : jmeter,
      process.platform === 'win32' ? ['/d', '/c', jmeter, ...args] : args,
      { cwd: root, windowsHide: true })
    let out = ''
    child.stdout.on('data', b => { out += b })
    child.stderr.on('data', b => { out += b })
    child.on('error', reject)
    child.on('close', code => code === 0 ? resolve(out) : reject(new Error(plan + ' exited ' + code + ': ' + out)))
  })
  const logText = fs.readFileSync(log, 'utf8')
  if (!fs.existsSync(jtl)) throw new Error(plan + ' produced no JTL: ' + output + '\n' + logText)
  if (serverError) throw serverError
  return { rows: csvRows(fs.readFileSync(jtl, 'utf8')), logText }
}

async function checkAdmins() {
  const adminPlans = ['auth-login.jmx', 'auth-me.jmx', 'org-questionnaires.jmx', 'report-dashboard.jmx', 'exam-answer-page.jmx', 'exam-answer-unsubmitted.jmx', 'exam-answer-unsubmitted-count.jmx']
  for (const plan of adminPlans) {
    requests = []; scenario = 'admin'
    const result = await runPlan(plan)
    assert.equal(requests.length, 1, plan + ': ' + requests.join(', '))
    assert.ok(result.rows.length && result.rows.every(row => row.success === 'true'), plan + ': ' + JSON.stringify(result.rows))
    console.log('PASS ' + plan)
  }
  await checkTokenGenerator()
}

async function checkTokenGenerator() {
  requests = []; scenario = 'tokens'
  const outputFile = path.join(temp, 'generated-tokens.csv')
  const generator = path.join(root, 'loadtest/scripts/generate-admin-tokens.mjs')
  await new Promise((resolve, reject) => {
    const child = spawn(process.execPath, [generator, '--base-url', 'http://127.0.0.1:' + server.address().port + '/survey-api', '--accounts', adminPath, '--output', outputFile, '--limit', '1'], { cwd: temp, windowsHide: true })
    let out = ''
    child.stdout.on('data', b => { out += b })
    child.stderr.on('data', b => { out += b })
    child.on('error', reject)
    child.on('close', code => code === 0 ? resolve() : reject(new Error('token generator exited ' + code + ': ' + out)))
  })
  if (serverError) throw serverError
  assert.deepEqual(requests, ['POST /survey-api/auth/login', 'GET /survey-api/org/questionnaires'])
  const records = csvRows(fs.readFileSync(outputFile, 'utf8'))
  assert.equal(records.length, 1)
  assert.equal(records[0].token, 'admin-mock')
  assert.equal(records[0].questionnaireId, '123')
  console.log('PASS admin token generator against localhost')
}

async function main() {
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  if (process.argv.includes('--admin-only')) return checkAdmins()
  if (process.argv.includes('--tokens-only')) return checkTokenGenerator()
  scenario = 'no-submit'
  let result = await runPlan('student-full-flow.jmx')
  assert.deepEqual(requests, ['POST /survey-api/exam/login', 'GET /survey-api/exam/my-questionnaires', 'POST /survey-api/exam/questionnaire/123', 'GET /survey-api/exam/me', 'GET /survey-api/question/paper', 'POST /survey-api/exam/logout'])
  assert.ok(result.rows.every(row => row.success === 'true'), JSON.stringify(result.rows))
  assert.ok(fs.existsSync(path.join(temp, 'student-full-flow-no-submit-html', 'index.html')))
  console.log('PASS student flow, default submission disabled')
  if (process.argv.includes('--report-only')) return

  requests = []; bodies = []; loginCount = 0; submitCount = 0; scenario = 'two-students'
  result = await runPlan('student-full-flow.jmx', ['-Jsubmit_enabled=true', '-Jthreads=2', '-Jstudent_accounts=' + twoStudentsPath])
  assert.equal(loginCount, 2)
  assert.equal(submitCount, 2)
  assert.notEqual(bodies[0].submissionId, bodies[1].submissionId)
  assert.ok(result.rows.every(row => row.success === 'true'), JSON.stringify(result.rows))
  assert.equal(new Set(result.rows.filter(row => row.label === 'POST /exam/answer/submit').map(row => row.userId)).size, 2)
  console.log('PASS two distinct student sessions and submission IDs')
  if (process.argv.includes('--two-only')) return

  requests = []; bodies = []; loginCount = 0; submitCount = 0; scenario = 'retry'
  result = await runPlan('student-full-flow.jmx', ['-Jsubmit_enabled=true', '-Jlogin_attempts=2', '-Jsubmit_attempts=2'])
  assert.equal(loginCount, 2)
  assert.equal(submitCount, 2)
  assert.deepEqual(bodies[0], bodies[1])
  const submissions = result.rows.filter(row => row.label === 'POST /exam/answer/submit')
  assert.deepEqual(submissions.map(row => row.success), ['false', 'true'])
  assert.equal(submissions[0].submissionId, bodies[0].submissionId)
  assert.equal(submissions[1].submissionId, bodies[0].submissionId)
  console.log('PASS bounded login/submission retries and stable submissionId')

  requests = []; scenario = 'wrong-paper'; loginCount = 0
  result = await runPlan('student-full-flow.jmx')
  assert.deepEqual(requests, ['POST /survey-api/exam/login', 'GET /survey-api/exam/my-questionnaires'])
  assert.ok(result.rows.some(row => row.success === 'false'))
  console.log('PASS student stops on wrong questionnaire')

  const wrongAnswers = path.join(temp, 'wrong-answers')
  fs.mkdirSync(wrongAnswers)
  fs.writeFileSync(path.join(wrongAnswers, '123.json'), JSON.stringify({ answers: [{ questionId: 999, value: 'A' }] }))
  requests = []; scenario = 'wrong-answers'; loginCount = 0
  result = await runPlan('student-full-flow.jmx', ['-Jsubmit_enabled=true', '-Janswers_dir=' + wrongAnswers])
  assert.ok(requests.includes('GET /survey-api/question/paper'))
  assert.ok(!requests.includes('POST /survey-api/exam/answer/submit'))
  assert.ok(result.rows.some(row => row.success === 'false'))
  console.log('PASS answer IDs checked against the actual paper')

  requests = []; scenario = 'missing-answers'; loginCount = 0
  result = await runPlan('student-full-flow.jmx', ['-Jsubmit_enabled=true', '-Janswers_dir=' + path.join(temp, 'missing')])
  assert.deepEqual(requests, [])
  assert.ok(result.rows.some(row => row.success === 'false'))
  console.log('PASS missing answers stop before any request')

  const brokenGroovy = path.join(temp, 'broken-groovy')
  fs.mkdirSync(brokenGroovy)
  for (const file of fs.readdirSync(path.join(root, 'loadtest/jmeter/groovy'))) {
    if (file !== 'student-assert.groovy') fs.copyFileSync(path.join(root, 'loadtest/jmeter/groovy', file), path.join(brokenGroovy, file))
  }
  requests = []; scenario = 'broken-assert'; loginCount = 0
  result = await runPlan('student-full-flow.jmx', ['-Jsubmit_enabled=true', '-Jgroovy_dir=' + brokenGroovy])
  assert.deepEqual(requests, ['POST /survey-api/exam/login', 'GET /survey-api/exam/my-questionnaires'])
  assert.ok(result.rows.some(row => row.success === 'false'))
  console.log('PASS missing assertion script cannot reach submission')

  if (process.argv.includes('--student-only')) return
  await checkAdmins()
}

main().catch(error => { console.error(error.stack); process.exitCode = 1 }).finally(() => {
  server.close()
  const expectedParent = path.resolve(os.tmpdir())
  if (path.dirname(path.resolve(temp)) === expectedParent && path.basename(temp).startsWith('survey-jmeter-mock-')) {
    fs.rmSync(temp, { recursive: true, force: true })
  }
})

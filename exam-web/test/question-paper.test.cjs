const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const path = require('node:path')
const test = require('node:test')
const Vue = require('vue')
const compiler = require('vue-template-compiler')
const { transformSync } = require('@babel/core')
const errorMessages = loadModule(readFileSync(path.join(__dirname, '../../web-shared/errorMessages.mjs'), 'utf8'), {})

// 使用工程已有的编译器加载真实页面逻辑，网络与子组件是此处唯一的替身。
function loadModule (source, imports) {
  const { code } = transformSync(source, {
    babelrc: false,
    configFile: false,
    plugins: ['@babel/plugin-transform-modules-commonjs']
  })
  const module = { exports: {} }
  new Function('require', 'module', 'exports', code)(name => {
    assert.ok(Object.hasOwn(imports, name), '未声明的测试依赖：' + name)
    return imports[name]
  }, module, module.exports)
  return module.exports
}

const homeSource = readFileSync(path.join(__dirname, '../src/views/Home.vue'), 'utf8')
const home = compiler.parseComponent(homeSource)
const fixture = JSON.parse(readFileSync(path.join(__dirname, '../../docs/question/questionnaire-sample.json'), 'utf8'))
const paper = () => ({
  questionnaire: { id: fixture.id, name: fixture.name, allowMultiple: false, status: 1 },
  questions: structuredClone(fixture.questions),
  rules: structuredClone(fixture.rules)
})

function page (fetchQuestionPaper, questionnaireId = fixture.id, submitPaper = async () => {}) {
  const component = loadModule(home.script.content, {
    '@/api/exam': { fetchQuestionPaper, submitAnswers: submitPaper },
    '@/components/ExamLayout.vue': {},
    '@/components/GradientButton.vue': {},
    '@/components/exam/QuestionList.vue': {},
    '@/components/exam/QuestionNavigator.vue': {},
    '@/components/exam/SubmitConfirmDialog.vue': {},
    '@shared/errorMessages.mjs': errorMessages,
    '@/utils/submission': {
      getOrCreateSubmissionId: (userId, questionnaireId) => 'submission-' + userId + '-' + questionnaireId,
      clearSubmissionIntent: () => {}
    },
    '@shared/question': {
      clearDraft: () => {},
      evaluateRules: (questions, rules, answers) => ({
        states: {},
        questions: questions.map(q => ({ ...q, isRequired: Number(q.isRequired) === 1 })),
        answers,
        clearedIds: []
      }),
      initAnswers: questions => Object.fromEntries(questions.map(q => [String(q.id), undefined])),
      toPayload: (questions, answers) => questions
        .filter(q => answers[String(q.id)] !== undefined)
        .map(q => ({ questionId: Number(q.id), value: answers[String(q.id)] })),
      validateAll: () => ({ ok: true, missing: [], errors: [] })
    }
  }).default
  const vm = new Vue(component)
  const redirects = []
  vm.$store = { state: { profile: { userId: '1001', questionnaireId } }, getters: {} }
  vm.$router = {
    replace: target => redirects.push(target),
    push: target => redirects.push(target)
  }
  return { vm, redirects }
}

test('取题API使用公开路径和已选问卷参数，不调用内部接口或交卷', async () => {
  const calls = []
  const expected = paper()
  const api = loadModule(readFileSync(path.join(__dirname, '../src/api/exam.js'), 'utf8'), {
    '@/utils/request': {
      get: (...args) => { calls.push(args); return Promise.resolve(expected) },
      post: (...args) => { calls.push(args); return Promise.resolve({}) }
    }
  })
  assert.deepEqual(await api.fetchQuestionPaper(fixture.id), expected)
  assert.deepEqual(calls, [['/question/paper', { params: { questionnaireId: fixture.id } }]])

  await api.submitAnswers([{ questionId: 1, value: 'A' }], 'submission-id')
  assert.deepEqual(calls[1], ['/exam/answer/submit', {
    submissionId: 'submission-id',
    answers: [{ questionId: 1, value: 'A' }]
  }])
})

test('页面模板编译通过，并接入题目列表和答题卡', () => {
  const compiled = compiler.compile(home.template.content)
  assert.deepEqual(compiled.errors, [])
  assert.match(compiled.render, /question-list/)
  assert.match(compiled.render, /question-navigator/)
  assert.match(compiled.render, /exam-layout/)
  assert.match(compiled.render, /gradient-button/)
  assert.match(home.template.content, /<gradient-button :loading="loading" @click="start">/)
  assert.match(home.template.content, /submit-confirm-dialog/)
  assert.match(home.template.content, /提交问卷/)
})

test('确认页显示当前选中问卷的名称，缺失时使用编号兜底', () => {
  for (const [id, name, expected] of [
    [1, '小学学生问卷', '小学学生问卷'],
    [2, '小学体育问卷', '小学体育问卷'],
    [2, null, '问卷 #2'],
    [null, null, '—']
  ]) {
    const { vm } = page(async () => paper(), id)
    vm.$store.state.profile.questionnaireName = name
    assert.equal(vm.cells.find(cell => cell.label === '问卷').value, expected)
  }
})

test('点击开始读取嵌套整卷，保留六题型、矩阵、规则与boolean策略', async () => {
  const expected = paper()
  const snapshot = JSON.parse(JSON.stringify(expected))
  const calls = []
  const { vm } = page(async id => { calls.push(id); return expected })
  assert.equal(vm.paper, null)
  assert.equal(calls.length, 0)
  await vm.start()
  assert.deepEqual(calls, [fixture.id])
  assert.deepEqual(JSON.parse(JSON.stringify(vm.paper)), snapshot)
  assert.deepEqual(vm.paper.questions.map(q => q.qType), [1, 2, 3, 4, 5, 6])
  assert.equal(vm.paper.questionnaire.allowMultiple, false)
  assert.equal(vm.loading, false)
  assert.equal(vm.loadError, '')
})

test('请求未完成时拦截重复点击；加载后不再取题覆盖试填答案', async () => {
  let resolve
  let calls = 0
  const { vm } = page(() => { calls++; return new Promise(done => { resolve = done }) })
  const pending = vm.start()
  assert.equal(vm.loading, true)
  await vm.start()
  assert.equal(calls, 1)
  resolve(paper())
  await pending
  vm.onAnswer({ id: String(fixture.questions[0].id), value: 'A' })
  await vm.start()
  assert.equal(calls, 1)
  assert.equal(vm.answers[String(fixture.questions[0].id)], 'A')
})

test('失败保留错误原因、不显示假题目，重试成功后清除错误', async () => {
  let fail = true
  const { vm } = page(async () => {
    if (fail) throw new Error('问卷未发布')
    return paper()
  })
  await vm.start()
  assert.equal(vm.loadError, '问卷未发布')
  assert.equal(vm.paper, null)
  assert.equal(vm.loading, false)
  fail = false
  await vm.start()
  assert.equal(vm.loadError, '')
  assert.equal(vm.paper.questionnaire.id, fixture.id)
})

test('未选卷时返回选卷页，不发取题请求', async () => {
  const { vm, redirects } = page(() => assert.fail('不应请求'), null)
  await vm.start()
  assert.deepEqual(redirects, ['/questionnaires'])
  assert.equal(vm.loading, false)
})

test('拒绝内部扁平DTO、跨卷响应或缺失数组，避免白屏或展示错误问卷', async () => {
  for (const response of [null, fixture, { ...paper(), questions: null }, { ...paper(), rules: null },
    { ...paper(), questionnaire: { id: fixture.id + 1 } }]) {
    const { vm } = page(async () => response)
    await vm.start()
    assert.equal(vm.paper, null)
    assert.match(vm.loadError, /数据格式异常/)
    assert.equal(vm.loading, false)
  }
})

test('空题目数组可正常读取，页面提供空态', async () => {
  const { vm } = page(async () => ({ ...paper(), questions: [], rules: [] }))
  await vm.start()
  assert.equal(vm.paper.questions.length, 0)
  assert.equal(vm.loadError, '')
  assert.match(home.template.content, /该问卷暂无题目/)
})

test('六题型试填均按真实题目ID响应式存储，换页实例不复用旧答案', async () => {
  const { vm } = page(async () => paper())
  await vm.start()
  const values = ['A', ['A', 'B'], '1', '试填文字', { r1: 'c1', r2: 'c2' }, 'B']
  for (const [index, question] of vm.paper.questions.entries()) {
    vm.onAnswer({ id: String(question.id), value: values[index] })
    assert.deepEqual(vm.answers[String(question.id)], values[index])
    assert.equal(vm.currentId, String(question.id))
  }
  await Vue.nextTick()
  const next = page(async () => paper()).vm
  assert.deepEqual(next.answers, {})
  assert.equal(next.paper, null)
})

test('答题卡按渲染器真实锚点定位题目', () => {
  const { vm } = page(async () => paper())
  const previous = global.document
  const calls = []
  global.document = {
    getElementById: id => {
      calls.push(id)
      return { scrollIntoView: options => calls.push(options) }
    }
  }
  try {
    vm.jumpToQuestion('113')
    assert.equal(vm.currentId, '113')
    assert.deepEqual(calls, ['q-113', { behavior: 'smooth', block: 'start' }])
  } finally {
    if (previous === undefined) delete global.document
    else global.document = previous
  }
})

test('未触发规则时按可见题目提交，成功后可返回选卷', async () => {
  const submitted = []
  const { vm, redirects } = page(async () => paper(), fixture.id, async (answers, submissionId) => {
    submitted.push({ answers, submissionId })
  })
  await vm.start()
  vm.onAnswer({ id: String(fixture.questions[0].id), value: 'A' })
  vm.openSubmit()
  await vm.confirmSubmit()
  assert.equal(vm.submitted, true)
  assert.equal(submitted.length, 1)
  assert.equal(submitted[0].answers[0].questionId, Number(fixture.questions[0].id))
  assert.equal(submitted[0].submissionId, 'submission-1001-' + fixture.id)

  assert.equal(vm.retryAnswering, undefined)
  const successCard = home.template.content.match(/<el-card v-if="submitted"[\s\S]*?<\/el-card>/)[0]
  assert.doesNotMatch(successCard, /再次填写|retryAnswering/)
  assert.match(successCard, /@click="changeQuestionnaire">返回选择问卷/)
  vm.changeQuestionnaire()
  assert.deepEqual(redirects, ['/questionnaires'])
})

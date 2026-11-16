const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const path = require('node:path')
const test = require('node:test')
const Vue = require('vue')
const compiler = require('vue-template-compiler')
const { transformSync } = require('@babel/core')

const sharedDir = path.join(__dirname, '../../web-shared/question')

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

function loadSharedFile (file, imports = {}) {
  return loadModule(readFileSync(path.join(sharedDir, file), 'utf8'), imports)
}

function loadComponent (file, imports = {}) {
  const source = readFileSync(path.join(sharedDir, 'components', file), 'utf8')
  const component = compiler.parseComponent(source)
  assert.deepEqual(compiler.compile(component.template.content).errors, [])
  return loadModule(component.script.content, imports).default
}

function plainAxis (items) {
  return (items || []).map(item => ({ key: item.key, label: item.label }))
}

const constants = loadSharedFile('constants.js')
const questionUtils = loadSharedFile('utils/question.js')
const validate = loadSharedFile('utils/validate.js', {
  '../constants': constants,
  './question': questionUtils
})
const rules = loadSharedFile('utils/rules.js', {
  '../constants': constants,
  './question': questionUtils,
  './validate': validate
})
const answer = loadSharedFile('utils/answer.js', {
  '../constants': constants,
  './validate': validate
})
const rendererComponent = loadComponent('QuestionRenderer.vue', {
  './QuestionStem.vue': {},
  './SingleChoice.vue': {},
  './MultipleChoice.vue': {},
  './ScaleQuestion.vue': {},
  './TextQuestion.vue': {},
  './MatrixQuestion.vue': {},
  './AttentionCheck.vue': {},
  './MultiInputQuestion.vue': {},
  './MultipleInputQuestion.vue': {},
  './SingleNumberQuestion.vue': {},
  '../constants': constants,
  '../utils/question': questionUtils
})
const matrixComponent = loadComponent('MatrixQuestion.vue')
const fixture = JSON.parse(readFileSync(path.join(__dirname, '../../docs/question/questionnaire-sample.json'), 'utf8'))
const rawMatrix = fixture.questions.find(q => q.qType === 5)

test('六种题型多次归一化后保持一致，矩阵配置不丢失', () => {
  fixture.questions.forEach(raw => {
    const once = questionUtils.normalizeQuestion(raw)
    assert.deepEqual(questionUtils.normalizeQuestion(once), once, raw.title)
  })
})

test('矩阵题经过规则、渲染、逐行校验和提交后保留行列及答案', () => {
  for (const raw of [
    rawMatrix,
    { ...rawMatrix, matrixCfg: JSON.stringify(rawMatrix.matrixCfg) },
    { ...rawMatrix, matrixCfg: undefined, matrix_cfg: rawMatrix.matrixCfg }
  ]) {
    const visible = rules.evaluateRules([raw], [], {}).questions
    const renderer = new Vue({ ...rendererComponent, propsData: { question: visible[0] } })
    assert.equal(renderer.componentName, 'MatrixQuestion')
    assert.deepEqual(renderer.model.matrix, rawMatrix.matrixCfg)

    const matrix = new Vue({ ...matrixComponent, propsData: { question: renderer.model } })
    assert.deepEqual(plainAxis(matrix.rows), rawMatrix.matrixCfg.rows)
    assert.deepEqual(plainAxis(matrix.cols), rawMatrix.matrixCfg.cols)
    matrix.$on('input', value => { matrix.value = value })
    matrix.onPick('r1', 'A')
    assert.equal(matrix.rowValue('r1'), 'A')
    const partial = { [raw.id]: matrix.value }
    assert.equal(validate.validateAll(visible, partial).ok, false)
    assert.match(validate.validateAll(visible, partial).errors[0].msg, /按时起床/)

    matrix.onPick('r2', 'C')
    const answers = { [raw.id]: matrix.value }
    const updated = rules.evaluateRules([raw], [], answers).questions
    assert.deepEqual(questionUtils.normalizeQuestion(updated[0]).matrix, rawMatrix.matrixCfg)
    assert.equal(validate.validateAll(updated, answers).ok, true)
    assert.deepEqual(answer.toPayload(updated, answers), [
      { questionId: raw.id, value: { r1: 'A', r2: 'C' } }
    ])
  }
})

test('缺少矩阵配置时仍保留空配置，供渲染器提示题库错误', () => {
  const raw = { ...rawMatrix, matrixCfg: null }
  const visible = rules.evaluateRules([raw], [], {}).questions
  const renderer = new Vue({ ...rendererComponent, propsData: { question: visible[0] } })
  assert.deepEqual(renderer.model.matrix, { rows: [], cols: [] })
})

const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const path = require('node:path')
const test = require('node:test')
const { transformSync } = require('@babel/core')

function loadModule (file, imports) {
  const source = readFileSync(path.join(__dirname, '../../web-shared/question', file), 'utf8')
  const { code } = transformSync(source, {
    babelrc: false,
    configFile: false,
    plugins: ['@babel/plugin-transform-modules-commonjs']
  })
  const module = { exports: {} }
  new Function('require', 'module', 'exports', code)(name => imports[name], module, module.exports)
  return module.exports
}

function loadShared () {
  const constants = loadModule('constants.js', {})
  const question = loadModule('utils/question.js', {})
  const validate = loadModule('utils/validate.js', {
    '../constants': constants,
    './question': question
  })
  const rules = loadModule('utils/rules.js', {
    '../constants': constants,
    './question': question,
    './validate': validate
  })
  return { constants, question, validate, rules }
}

const { rules: engine } = loadShared()

function option (key, label, other = false) {
  return { key, label, score: null, isOther: other }
}

function question (id, qType, isRequired = 0, options = null) {
  return {
    id, questionnaireId: 1, orderNo: id, qNo: 'Q' + id, title: '题目' + id, qType,
    isRequired, options: options || [option('A', 'A'), option('B', 'B')],
    matrixCfg: null
  }
}

function rule (source, target, action, trigger = null) {
  return { sourceQuestionId: source, targetQuestionId: target, action, triggerValue: trigger }
}

test('显示和隐藏动作按选项重算', () => {
  const questions = [question(1, 1, 1), question(2, 1)]
  const hidden = engine.evaluateRules(questions, [rule(1, 2, 2, 'A')], { 1: 'A' })
  assert.equal(hidden.states[2].visible, false)
  assert.deepEqual(hidden.clearedIds, [])

  const visible = engine.evaluateRules(questions, [rule(1, 2, 2, 'A')], { 1: 'B' })
  assert.equal(visible.states[2].visible, true)
})

test('必答和免答动作覆盖有效必答状态', () => {
  const questions = [question(1, 1, 1), question(2, 1, 0)]
  const required = engine.evaluateRules(questions, [rule(1, 2, 3, 'A')], { 1: 'A' })
  assert.equal(required.states[2].required, true)
  const optional = engine.evaluateRules(questions, [rule(1, 2, 4, 'A')], { 1: 'A' })
  assert.equal(optional.states[2].required, false)
})

test('多选任意命中、其他项 key 和隐藏源题都正确处理', () => {
  const questions = [
    question(1, 2, 1, [option('A', 'A'), option('B', 'B'), option('OTHER', '其他', true)]),
    question(2, 1),
    question(3, 1)
  ]
  const evaluation = engine.evaluateRules(questions, [
    rule(1, 2, 2, 'OTHER'),
    rule(2, 3, 1, 'B')
  ], { 1: ['other:游泳'], 2: 'B' })
  assert.equal(evaluation.states[2].visible, false)
  assert.equal(evaluation.states[3].visible, false)

  const other = engine.evaluateRules(questions, [rule(1, 2, 1, 'OTHER')], {
    1: ['other:游泳']
  })
  assert.equal(other.states[2].visible, true)
})

test('隐藏题答案被递归清空，重新计算后只保留可见题', () => {
  const questions = [question(1, 1, 1), question(2, 1), question(3, 1)]
  const evaluation = engine.evaluateRules(questions, [
    rule(1, 2, 2, 'A'),
    rule(2, 3, 2, 'B')
  ], { 1: 'A', 2: 'B', 3: 'A' })
  assert.equal(evaluation.states[2].visible, false)
  assert.equal(evaluation.states[3].visible, true)
  assert.equal(evaluation.answers[2], undefined)
  assert.deepEqual(evaluation.questions.map(item => item.id), ['1', '3'])
})

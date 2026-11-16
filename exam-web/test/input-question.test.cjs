const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const path = require('node:path')
const test = require('node:test')
const Vue = require('vue')
const compiler = require('vue-template-compiler')
const { transformSync } = require('@babel/core')

const shared = path.join(__dirname, '../../web-shared/question')
function load (source, imports) {
  const { code } = transformSync(source, { babelrc: false, configFile: false, plugins: ['@babel/plugin-transform-modules-commonjs'] })
  const module = { exports: {} }
  new Function('require', 'module', 'exports', code)(name => {
    assert.ok(Object.hasOwn(imports, name), '未声明的测试依赖：' + name)
    return imports[name]
  }, module, module.exports)
  return module.exports
}
function file (name, imports = {}) { return load(readFileSync(path.join(shared, name), 'utf8'), imports) }
function component (name) {
  const source = compiler.parseComponent(readFileSync(path.join(shared, 'components', name), 'utf8'))
  assert.deepEqual(compiler.compile(source.template.content).errors, [])
  return load(source.script.content, { './FieldInput.vue': {} }).default
}
const constants = file('constants.js')
const question = file('utils/question.js')
const validate = file('utils/validate.js', { '../constants': constants, './question': question })
const answer = file('utils/answer.js', { '../constants': constants, './validate': validate })
const rules = file('utils/rules.js', { '../constants': constants, './question': question, './validate': validate })
const MultiInput = component('MultiInputQuestion.vue')
const MultipleInput = component('MultipleInputQuestion.vue')
const SingleNumber = component('SingleNumberQuestion.vue')

function field (key, label, type = 'integer') {
  return { key, label, type, unit: '人', required: true, min: 0, max: 100 }
}
function base (id, qType, inputCfg, options = []) {
  return { id, qType, questionnaireId: 1, orderNo: id, qNo: String(id), title: '题目', isRequired: 1, options, inputCfg }
}
function option (key) { return { key, label: key, isOther: false, score: null } }
function interactive (componentType, q) {
  const vm = new Vue({ ...componentType, propsData: { question: q } })
  vm.$on('input', value => { vm.value = value })
  return vm
}

test('多填空支持行内位置、零值、独立字段及提交回显', () => {
  const q = base(13, 7, { fields: [field('a', '骨干'), field('b', '高级')], fixedValues: {} })
  q.title = '骨干{{a}}人，高级{{b}}人'
  const normalized = rules.evaluateRules([q], [], {}).questions[0]
  assert.deepEqual(question.normalizeQuestion(normalized).inputCfg, q.inputCfg)
  const vm = interactive(MultiInput, normalized)
  assert.equal(vm.parts.filter(part => part.field).length, 2)
  vm.setValue('a', '0')
  assert.equal(validate.validateOne(normalized, vm.value).ok, false)
  vm.setValue('b', '8')
  assert.equal(validate.validateOne(normalized, vm.value).ok, true)
  const payload = answer.toPayload([normalized], { 13: vm.value })
  assert.deepEqual(payload, [{ questionId: 13, value: { a: 0, b: 8 } }])
  assert.deepEqual(answer.fromPayload(payload)['13'], { a: 0, b: 8 })
  vm.setValue('a', '-1')
  assert.equal(validate.validateOne(normalized, vm.value).ok, false)
})

test('多选填空只提交已选字段，取消勾选清除数量，支持不附填选项和跳转', () => {
  const q = base(14, 8, { fields: [field('A', '国家级'), field('B', '省级')], fixedValues: {} }, [option('A'), option('B'), option('C')])
  const vm = interactive(MultipleInput, q)
  vm.toggle('A', true)
  assert.equal(validate.validateOne(q, vm.value).ok, false)
  vm.setValue('A', '2')
  vm.toggle('B', true)
  vm.setValue('B', '0')
  assert.equal(validate.validateOne(q, vm.value).ok, true)
  assert.deepEqual(answer.toPayload([q], { 14: vm.value })[0].value, { selected: ['A', 'B'], values: { A: 2, B: 0 } })
  assert.equal(rules.ruleMatches(q, vm.value, 'B'), true)
  vm.toggle('B', false)
  assert.equal(Object.hasOwn(vm.value.values, 'B'), false)
  vm.toggle('A', false)
  vm.toggle('C', true)
  assert.equal(validate.validateOne(q, vm.value).ok, true)
  assert.deepEqual(answer.toPayload([q], { 14: vm.value })[0].value, { selected: ['C'], values: {} })
})

test('单选加数量自动设置并校验固定值，切换选项清除旧值', () => {
  const q = base(22, 9, { fields: [field('quantity', '藏书量')], fixedValues: { B: 0 } }, [option('A'), option('B')])
  const vm = interactive(SingleNumber, q)
  vm.pick('B')
  assert.equal(vm.value.quantity, 0)
  assert.equal(validate.validateOne(q, vm.value).ok, true)
  assert.deepEqual(answer.toPayload([q], { 22: vm.value })[0].value, { selected: 'B', quantity: 0 })
  assert.equal(validate.validateOne(q, { selected: 'B', quantity: 5 }).ok, false)
  vm.pick('A')
  assert.equal(vm.value.quantity, '')
  assert.equal(validate.validateOne(q, vm.value).ok, false)
  vm.setQuantity('9')
  assert.equal(rules.ruleMatches(q, vm.value, 'A'), true)
  assert.equal(validate.validateOne(q, vm.value).ok, true)
})

test('其他内容为空时，必答和选答都在前端拦截', () => {
  for (const required of [0, 1]) {
    assert.equal(validate.validateOne({ qType: 2, isRequired: required }, ['A', 'other:  ']).ok, false)
    assert.equal(validate.validateOne({ qType: 2, isRequired: required }, ['other:']).ok, false)
    assert.equal(validate.validateOne({ qType: 1, isRequired: required }, 'other:').ok, false)
    assert.equal(validate.validateOne({ qType: 2, isRequired: required }, ['A', 'other:内容']).ok, true)
  }
})

test('小数保留六位精度并拒绝会被浏览器静默舍入的输入', () => {
  const decimal = { ...field('a', '比例', 'decimal'), max: null }
  const q = base(20, 7, { fields: [decimal], fixedValues: {} })
  assert.equal(validate.validateOne(q, { a: '0.000001' }).ok, true)
  assert.deepEqual(answer.toPayload([q], { 20: { a: '0.000001' } })[0].value, { a: 0.000001 })
  assert.equal(validate.validateOne(q, { a: '0.0000001' }).ok, false)
  assert.equal(validate.validateOne(q, { a: '123456789012.345678' }).ok, false)
})

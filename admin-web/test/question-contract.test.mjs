import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import test from 'node:test'
import {
  changeQuestionType, emptyQuestion, nextAxisKey, nextOptionKey,
  questionnaireRequest, questionRequest, ruleRequest
} from '../src/utils/questionContract.mjs'

const paper = JSON.parse(readFileSync(new URL('../../docs/question/questionnaire-sample.json', import.meta.url), 'utf8'))
const clone = value => JSON.parse(JSON.stringify(value))

for (const question of paper.questions) {
  test('六题型契约可序列化：qType=' + question.qType, () => {
    const request = questionRequest({ ...clone(question), _originalType: question.qType, extra: 'not sent' })
    const { id, ...expected } = question
    assert.deepEqual(request, expected)
    assert.equal('id' in request, false)
    assert.equal('_originalType' in request, false)
  })
}

test('创建问卷只提交白名单，不传 id/status/统计字段', () => {
  assert.deepEqual(questionnaireRequest({ id: 1, name: ' 测试 ', allowMultiple: 1, sortNo: 0, status: 1, qnCount: 3 }, false),
    { name: '测试', allowMultiple: 1, sortNo: 0 })
})

test('编辑问卷完整提交四个字段，空名称/非整数排序失败', () => {
  assert.deepEqual(questionnaireRequest({ name: '测试', allowMultiple: 0, sortNo: 2, status: 2 }, true),
    { name: '测试', allowMultiple: 0, sortNo: 2, status: 2 })
  assert.throws(() => questionnaireRequest({ name: ' ', allowMultiple: 1, sortNo: 0 }, false))
  assert.throws(() => questionnaireRequest({ name: '测试', allowMultiple: 1, sortNo: 0.5 }, false))
})

test('可空字段清空为 null，选项/矩阵不变成二次 JSON 字符串', () => {
  const question = clone(paper.questions[3])
  Object.assign(question, { qNo: '', section: ' ', scoreType: '' })
  const request = questionRequest(question)
  assert.equal(request.qNo, null)
  assert.equal(request.section, null)
  assert.equal(request.scoreType, null)
  assert.equal(request.matrixCfg, null)
  assert.deepEqual(request.options, [])
})

test('切换题型清理旧配置，注意力默认恰好一项 1 分', () => {
  const single = changeQuestionType(paper.questions[4], 1)
  assert.equal(single.matrixCfg, null)
  assert.equal(single.scoreType, null)
  const text = changeQuestionType(paper.questions[2], 4)
  assert.deepEqual(text.options, [])
  assert.equal(text.scoreType, null)
  const attention = changeQuestionType(paper.questions[0], 6)
  attention.options.forEach(item => { item.label = item.key })
  assert.equal(questionRequest({ ...attention, title: '请选择 B' }).scoreType, 'attention')
})

test('新题初始化包含所属卷和正整数顺序，不带假矩阵', () => {
  const draft = emptyQuestion(101, 7)
  assert.equal(draft.questionnaireId, 101)
  assert.equal(draft.orderNo, 7)
  assert.equal(draft.matrixCfg, null)
})

test('新增 key 避开已有值，不对量表/OTHER 等稳定键重编号', () => {
  const values = [{ key: 'A' }, { key: 'C' }, { key: '1' }, { key: 'OTHER' }]
  assert.equal(nextOptionKey(values), 'B')
  assert.equal(nextAxisKey([{ key: 'r1' }, { key: 'r3' }], 'r'), 'r2')
  assert.deepEqual(values.map(item => item.key), ['A', 'C', '1', 'OTHER'])
  const scale = questionRequest(clone(paper.questions[2]))
  assert.deepEqual(scale.options.map(item => item.key), paper.questions[2].options.map(item => item.key))
})

test('选项重复/非字符串 key 不发送', () => {
  const question = clone(paper.questions[0])
  question.options[1].key = question.options[0].key
  assert.throws(() => questionRequest(question), /重复/)
  question.options[1].key = 2
  assert.throws(() => questionRequest(question), /key/)
})

test('顺序和所属卷必须是正整数，不能依赖后端标量强转', () => {
  assert.throws(() => questionRequest({ ...paper.questions[0], orderNo: 0 }), /顺序/)
  assert.throws(() => questionRequest({ ...paper.questions[0], questionnaireId: '1' }), /问卷/)
})

test('不计分不得带分值，计分普通选项必须有分值', () => {
  const question = clone(paper.questions[2])
  assert.throws(() => questionRequest({ ...question, scoreType: null }), /清空/)
  question.options[0].score = null
  assert.throws(() => questionRequest(question), /填写分值/)
})

test('注意力题拒绝多个正确项；量表拒绝其他选项', () => {
  const attention = clone(paper.questions[5])
  attention.options.forEach(item => { item.score = 1 })
  assert.throws(() => questionRequest(attention), /仅一个/)
  const scale = clone(paper.questions[2])
  scale.options[0].isOther = true
  assert.throws(() => questionRequest(scale), /其他选项/)
})

test('矩阵行列要求完整且 key 唯一', () => {
  const matrix = clone(paper.questions[4])
  matrix.matrixCfg.rows[1].key = matrix.matrixCfg.rows[0].key
  assert.throws(() => questionRequest(matrix), /重复/)
})

test('规则只发送四个约定字段，触发值规范化', () => {
  const rule = { ...paper.rules[0], triggerValue: ' A, OTHER, A, ' }
  assert.deepEqual(ruleRequest(rule, paper.questions, paper.rules), {
    sourceQuestionId: rule.sourceQuestionId, targetQuestionId: rule.targetQuestionId,
    triggerValue: 'A,OTHER', action: rule.action
  })
  assert.equal(ruleRequest({ ...rule, triggerValue: ' ' }, paper.questions, paper.rules).triggerValue, null)
})

test('规则拒绝不存在选项、反向依赖和同目标多规则', () => {
  const rule = clone(paper.rules[0])
  assert.throws(() => ruleRequest({ ...rule, triggerValue: 'DOES_NOT_EXIST' }, paper.questions, paper.rules), /不存在/)
  assert.throws(() => ruleRequest({ ...rule, targetQuestionId: rule.sourceQuestionId }, paper.questions, paper.rules), /之前/)
  assert.throws(() => ruleRequest({ ...rule, id: null }, paper.questions, paper.rules), /最多/)
})

test('矩阵源题只允许任意有效作答触发', () => {
  const form = { sourceQuestionId: paper.questions[4].id, targetQuestionId: paper.questions[5].id, action: 1, triggerValue: 'A' }
  assert.throws(() => ruleRequest(form, paper.questions, []), /任意有效作答/)
  assert.equal(ruleRequest({ ...form, triggerValue: '' }, paper.questions, []).triggerValue, null)
})

test('新题型使用独立配置，旧题型仍保持原契约', () => {
  const multi = changeQuestionType(emptyQuestion(1, 1), 7)
  multi.title = '骨干{{f1}}人'
  multi.inputCfg.fields[0].label = '骨干教师'
  assert.equal(questionRequest(multi).inputCfg.fields[0].key, 'f1')

  const choice = changeQuestionType(emptyQuestion(1, 2), 8)
  choice.title = '课题'
  choice.options[0].label = '国家级'
  choice.options[1].label = '省级'
  assert.equal(questionRequest(choice).inputCfg.fields[0].key, 'A')
  choice.inputCfg.fields[0].key = 'Z'
  assert.throws(() => questionRequest(choice), /已有选项/)

  const single = changeQuestionType(emptyQuestion(1, 3), 9)
  single.title = '有图书室吗'
  single.options[0].label = '是'
  single.options[1].label = '否'
  single.inputCfg.fixedValues.B = 0
  assert.equal(questionRequest(single).inputCfg.fixedValues.B, 0)
  single.inputCfg.fixedValues.B = -1
  assert.throws(() => questionRequest(single), /固定数量/)

  const old = clone(paper.questions[0])
  assert.equal(Object.hasOwn(questionRequest(old), 'inputCfg'), false)
})

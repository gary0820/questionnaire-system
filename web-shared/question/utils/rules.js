/**
 * 条件规则引擎 —— 纯函数，答卷端和后端保持同一套语义。
 *
 * 规则只允许源题排在目标题之前，因此按题目顺序单次前向计算即可。
 * 每次从整卷答案重新计算，不继承上一次的显隐/必答状态。
 */

import { Q_TYPE, OTHER_PREFIX, RULE_ACTION } from '../constants'
import { normalizeQuestion, isRequiredOf } from './question'
import { isAnswered } from './validate'

function questionId (question) {
  return String(question.id)
}

function splitTrigger (value) {
  if (value === null || value === undefined || String(value).trim() === '') return null
  return new Set(String(value).split(',').map(item => item.trim()).filter(Boolean))
}

function selectedKeys (question, answer) {
  if (!isAnswered(question.qType, answer)) return []
  if (Number(question.qType) === Q_TYPE.MULTIPLE_INPUT) return answer.selected || []
  if (Number(question.qType) === Q_TYPE.SINGLE_NUMBER) return [answer.selected]
  if (Number(question.qType) === Q_TYPE.MULTIPLE) {
    return (Array.isArray(answer) ? answer : []).map(toOptionKey.bind(null, question))
  }
  return [toOptionKey(question, answer)]
}

function toOptionKey (question, value) {
  const text = value === undefined || value === null ? '' : String(value)
  if (text.indexOf(OTHER_PREFIX) !== 0) return text
  const other = (question.options || []).find(option => option.isOther)
  return other ? other.key : text
}

export function ruleMatches (question, answer, triggerValue) {
  if (!question || !isAnswered(question.qType, answer)) return false
  const triggers = splitTrigger(triggerValue)
  if (triggers === null) return true
  return selectedKeys(question, answer).some(key => triggers.has(key))
}

/**
 * @returns {{states: Object, questions: Array, answers: Object, clearedIds: string[]}}
 * states[id] = { visible, required }
 * questions 只返回可见题目，并将 isRequired 替换为规则计算后的有效值。
 */
export function evaluateRules (questions, rules, answers) {
  const normalized = (questions || [])
    .map(normalizeQuestion)
    .filter(Boolean)
    .sort((a, b) => a.orderNo - b.orderNo || String(a.id).localeCompare(String(b.id)))
  const nextAnswers = { ...(answers || {}) }
  const cleared = new Set()

  let evaluation
  while (true) {
    evaluation = evaluateOnce(normalized, rules || [], nextAnswers)
    let changed = false
    normalized.forEach(question => {
      const id = questionId(question)
      if (!evaluation.states[id].visible && isAnswered(question.qType, nextAnswers[id])) {
        nextAnswers[id] = undefined
        cleared.add(id)
        changed = true
      }
    })
    if (!changed) break
  }

  const visibleQuestions = normalized
    .filter(question => evaluation.states[questionId(question)].visible)
    .map(question => ({
      ...question,
      isRequired: evaluation.states[questionId(question)].required
    }))

  return {
    states: evaluation.states,
    questions: visibleQuestions,
    answers: nextAnswers,
    clearedIds: Array.from(cleared)
  }
}

function evaluateOnce (questions, rules, answers) {
  const byId = new Map(questions.map(question => [questionId(question), question]))
  const rulesByTarget = new Map()
  rules.forEach(rule => {
    const targetId = String(rule.targetQuestionId)
    if (!rulesByTarget.has(targetId)) rulesByTarget.set(targetId, rule)
  })

  const states = {}
  questions.forEach(question => {
    const id = questionId(question)
    const state = {
      visible: true,
      required: isRequiredOf(question)
    }
    const rule = rulesByTarget.get(id)
    if (rule) {
      const source = byId.get(String(rule.sourceQuestionId))
      const sourceState = source ? states[String(source.id)] : null
      const hit = !!sourceState && sourceState.visible &&
        ruleMatches(source, answers[String(source.id)], rule.triggerValue)
      switch (Number(rule.action)) {
        case RULE_ACTION.SHOW:
          state.visible = hit
          break
        case RULE_ACTION.HIDE:
          state.visible = !hit
          break
        case RULE_ACTION.REQUIRED:
          state.required = hit
          break
        case RULE_ACTION.OPTIONAL:
          state.required = !hit
          break
        default:
          break
      }
    }
    states[id] = state
  })
  return { states }
}

export function ruleConditionText (question, triggerValue) {
  const triggers = splitTrigger(triggerValue)
  if (triggers === null) return '有效作答'
  const labels = Array.from(triggers).map(key => {
    const option = ((question && question.options) || []).find(item => item.key === key)
    return option ? option.label : key
  })
  return labels.join(' / ')
}

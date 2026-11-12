import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const TEST_DIR = resolve(fileURLToPath(new URL('.', import.meta.url)))
const SRC = resolve(TEST_DIR, '../src')

function source (path) {
  return readFileSync(resolve(SRC, path), 'utf8')
}

test('共享选项接口保持独立路径和最小职责', () => {
  const questionApi = source('api/question.js')
  const roleApi = source('api/role.js')

  assert.match(questionApi, /request\.get\('\/questionnaire\/options'\)/)
  assert.match(questionApi, /request\.get\('\/question\/options'/)
  assert.match(roleApi, /request\.get\('\/role\/options'\)/)
  assert.match(roleApi, /request\.get\('\/role\/user-counts'\)/)
})

test('业务页面不再复用需要其他管理页面权限的列表接口', () => {
  const roster = source('views/roster/RosterManage.vue')
  const question = source('views/question/QuestionManage.vue')
  const rule = source('views/rule/RuleManage.vue')
  const role = source('views/role/RoleManage.vue')

  assert.match(roster, /listRoleOptions/)
  assert.doesNotMatch(roster, /listRoles/)

  assert.match(question, /listQuestionnaireOptions/)
  assert.doesNotMatch(question, /listQuestionnaires/)

  assert.match(rule, /listQuestionnaireOptions/)
  assert.match(rule, /listQuestionOptions/)
  assert.doesNotMatch(rule, /listQuestionnaires/)
  assert.doesNotMatch(rule, /listQuestions/)

  assert.match(role, /listQuestionnaireOptions/)
  assert.match(role, /listRoleUserCounts/)
  assert.doesNotMatch(role, /pageUser/)
  assert.doesNotMatch(role, /listQuestionnaires/)
})

test('名单 roles and option requests maintain independent loading state', () => {
  const roster = source('views/roster/RosterManage.vue')

  assert.match(roster, /roleLoading/)
  assert.match(roster, /:loading="roleLoading"/)
  assert.match(roster, /this\.loadData\(\)[\s\S]*this\.loadRoles\(\)/)
})

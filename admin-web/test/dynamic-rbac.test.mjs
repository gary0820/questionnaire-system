import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import {
  buildMenuRouteDefinitions,
  buildSidebarMenus,
  flattenMenuItems,
  menuRoutesSignature
} from '../src/utils/menuRoutes.mjs'
import { normalizeOrgSelection } from '../src/utils/orgSelection.mjs'

const menus = [
  {
    id: '1', name: '首页', type: 'C', path: '', component: 'Home',
    permission: 'survey:report:view', visible: 1,
    children: [{ id: '101', name: '导出', type: 'F', permission: 'survey:report:export' }]
  },
  {
    id: '2', name: '问卷管理', type: 'C', path: 'questionnaire', component: 'QuestionnaireManage',
    permission: 'survey:questionnaire:view', visible: 1, children: []
  }
]

test('动态菜单只生成路由，按钮不进入路由表', () => {
  const routes = buildMenuRouteDefinitions(menus, ['Home', 'QuestionnaireManage'])
  assert.deepEqual(routes.map(item => item.path), ['', 'questionnaire'])
  assert.equal(routes[0].meta.permission, 'survey:report:view')
  assert.equal(flattenMenuItems(menus).length, 2)
})

test('未知组件不会生成动态路由', () => {
  const unsafe = [...menus, {
    id: '3', name: '外部页面', type: 'C', path: 'external',
    component: 'https://example.com', visible: 1, children: []
  }]
  const routes = buildMenuRouteDefinitions(unsafe, ['Home', 'QuestionnaireManage'])
  assert.equal(routes.some(item => item.path === 'external'), false)
})

test('目录菜单按分类展示且不改变业务路由地址', () => {
  const categorized = [{
    id: '10000', name: '工作台', type: 'M', path: null, visible: 1,
    children: [menus[0]]
  }, {
    id: '20000', name: '问卷配置', type: 'M', path: null, visible: 1,
    children: [menus[1]]
  }]
  const sidebar = buildSidebarMenus(categorized)

  assert.deepEqual(sidebar.map(item => item.title), ['工作台', '问卷配置'])
  assert.deepEqual(sidebar[0].children.map(item => item.path), ['/'])
  assert.deepEqual(sidebar[1].children.map(item => item.path), ['/questionnaire'])
  assert.deepEqual(
    buildMenuRouteDefinitions(categorized, ['Home', 'QuestionnaireManage']).map(item => item.path),
    ['', 'questionnaire']
  )
})

test('父机构和其下级同时选中时只提交父机构', () => {
  const orgs = [
    { id: '1', parentId: null },
    { id: '2', parentId: '1' },
    { id: '3', parentId: '2' },
    { id: '4', parentId: null }
  ]
  assert.deepEqual(normalizeOrgSelection(orgs, ['1', '2', '3', '4']), ['1', '4'])
})

test('Vue Router 3 清理动态路由时重建 matcher', () => {
  const source = readFileSync(new URL('../src/router/index.js', import.meta.url), 'utf8')
  assert.doesNotMatch(source, /router\.removeRoute\s*\(/)
  assert.match(source, /router\.matcher = createRouter\(\)\.matcher/)
})

test('动态路由构建有重入保护', () => {
  const source = readFileSync(new URL('../src/router/index.js', import.meta.url), 'utf8')
  assert.match(source, /dynamicBuildInProgress/)
  assert.match(source, /if \(dynamicBuildInProgress\) return false/)
  assert.doesNotMatch(source, /name: 'Layout_'/)
})

test('菜单权限变化会触发动态路由签名变化', () => {
  const first = menuRoutesSignature(menus)
  const changed = JSON.parse(JSON.stringify(menus))
  changed[1].permission = 'survey:answer:detail'
  assert.notEqual(first, menuRoutesSignature(changed))
})

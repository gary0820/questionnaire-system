import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import test from 'node:test'
import { runInNewContext } from 'node:vm'

const require = createRequire(import.meta.url)
const Vue = require('vue')
const compiler = require('vue-template-compiler')
const babel = require('@babel/core')

function loadComponent (relativePath, { env = {}, dependencies = {} } = {}) {
  const source = readFileSync(new URL(relativePath, import.meta.url), 'utf8')
  const descriptor = compiler.parseComponent(source)
  const script = babel.transformSync(descriptor.script.content, {
    babelrc: false,
    configFile: false,
    plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')]
  }).code
  const module = { exports: {} }
  runInNewContext(script, {
    module,
    exports: module.exports,
    process: { env },
    require: name => dependencies[name] || {}
  })
  return { ...module.exports.default, ...compiler.compileToFunctions(descriptor.template.content) }
}

function findComponent (node, tag) {
  if (node.componentOptions && node.componentOptions.tag === tag) return node
  const children = node.children || (node.componentOptions && node.componentOptions.children) || []
  for (const child of children) {
    const found = findComponent(child, tag)
    if (found) return found
  }
}

test('名单导入模板不再由前端静态文件或部署路径写死', () => {
  const rosterSource = readFileSync(new URL('../src/views/roster/RosterManage.vue', import.meta.url), 'utf8')
  const dialogSource = readFileSync(new URL('../src/components/base/ImportDialog.vue', import.meta.url), 'utf8')
  assert.doesNotMatch(rosterSource, /roster-import-template\.csv|school-id-import-template\.csv/)
  assert.doesNotMatch(rosterSource, /process\.env\.BASE_URL/)
  assert.doesNotMatch(dialogSource, /templateUrl|:href="templateUrl"/)
  assert.match(dialogSource, /@click="\$emit\('download-template'\)"/)
})

test('名单导入弹窗显示下载入口并调用后端模板接口', async () => {
  const importDialog = loadComponent('../src/components/base/ImportDialog.vue')
  const calls = []
  const roster = loadComponent('../src/views/roster/RosterManage.vue', {
    dependencies: {
      '@/components/base/ImportDialog.vue': importDialog,
      '@/utils/areas': { AREA_OPTIONS: [] },
      '@/api/user': {
        rosterImportTemplateUrl: '/user/import/template',
        schoolIdImportTemplateUrl: '/user/school-id/import/template'
      },
      '@/api/role': {},
      '@/utils/protectedDownload': {
        protectedDownload: async (url, filename) => { calls.push([url, filename]) }
      },
      '@shared/errorMessages.mjs': { displayErrorMessage: error => error.message, safeUserMessage: message => message }
    }
  })
  const view = new Vue({ ...roster, created () {} })
  const dialogNode = findComponent(view._render(), 'import-dialog')
  assert.ok(dialogNode, '名单页面应包含导入弹窗')
  assert.ok(Object.prototype.hasOwnProperty.call(dialogNode.componentOptions.propsData, 'showTemplate'))

  const context = { downloadTemplate: roster.methods.downloadTemplate }
  await roster.methods.downloadRosterTemplate.call(context)
  await roster.methods.downloadSchoolIdTemplate.call(context)
  assert.deepEqual(calls, [
    ['/user/import/template', '名单导入模板.csv'],
    ['/user/school-id/import/template', '学校ID补录模板.csv']
  ])
  view.$destroy()
})

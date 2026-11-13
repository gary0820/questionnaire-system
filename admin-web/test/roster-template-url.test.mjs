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

test('名单导入模板链接跟随开发和生产环境的部署路径', () => {
  const importDialog = loadComponent('../src/components/base/ImportDialog.vue')
  for (const [baseUrl, expected] of [
    ['/', '/roster-import-template.csv'],
    ['/questionnairemanager/', '/questionnairemanager/roster-import-template.csv']
  ]) {
    const roster = loadComponent('../src/views/roster/RosterManage.vue', {
      env: { BASE_URL: baseUrl },
      dependencies: {
        '@/components/base/ImportDialog.vue': importDialog,
        '@/utils/areas': { AREA_OPTIONS: [] }
      }
    })
    const view = new Vue({ ...roster, created () {} })
    const dialogNode = findComponent(view._render(), 'import-dialog')
    assert.ok(dialogNode, '名单页面应包含导入弹窗')

    const dialog = new Vue({
      ...importDialog,
      propsData: dialogNode.componentOptions.propsData,
      components: {
        'el-dialog': { props: ['visible'] },
        'el-link': { props: ['href'] }
      }
    })
    const link = findComponent(dialog._render(), 'el-link')
    assert.ok(link, '导入弹窗应显示模板下载链接')
    assert.equal(link.componentOptions.propsData.href, expected)
    dialog.$destroy()
    view.$destroy()
  }
})

import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'
import { runInNewContext } from 'node:vm'
import * as errorMessages from '../../web-shared/errorMessages.mjs'

const require = createRequire(import.meta.url)
const Vue = require('vue')
const compiler = require('vue-template-compiler')
const babel = require('@babel/core')
const panelPath = resolve(fileURLToPath(new URL('.', import.meta.url)), '../src/views/answer/UnsubmittedPanel.vue')
const descriptor = compiler.parseComponent(readFileSync(panelPath, 'utf8'))
const compiledScript = babel.transformSync(descriptor.script.content, {
  babelrc: false,
  configFile: false,
  plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')]
}).code
const compiledTemplate = compiler.compileToFunctions(descriptor.template.content)

function deferred () {
  let resolve
  let reject
  const promise = new Promise((resolvePromise, rejectPromise) => {
    resolve = resolvePromise
    reject = rejectPromise
  })
  return { promise, resolve, reject }
}

function createPanel (api, schoolScoped = false) {
  const module = { exports: {} }
  const dependencies = {
    '@/api/answer': api,
    '@/components/base/ProTable.vue': { props: ['showPager'] },
    '@/utils/areas': { AREA_OPTIONS: [] },
    '@/utils/download': {},
    '@/utils/answerExportTask': {},
    '@shared/errorMessages.mjs': errorMessages
  }
  runInNewContext(compiledScript, {
    module,
    exports: module.exports,
    require: id => dependencies[id] || {}
  })
  const vm = new Vue({
    ...module.exports.default,
    propsData: { schoolScoped },
    render: compiledTemplate.render,
    staticRenderFns: compiledTemplate.staticRenderFns,
    created () {}
  })
  vm.$message = { error () {} }
  vm.applied = { questionnaireIds: [], city: '', county: '', realName: '', schoolName: '' }
  return vm
}

function renderedPagination (vm) {
  const children = vm._render().children
  const table = children.find(child => child.componentOptions && child.componentOptions.tag === 'pro-table')
  const fallback = children.find(child => child.data && child.data.staticClass === 'unsubmitted__pager')
  return { showPager: table.componentOptions.propsData.showPager, fallback: Boolean(fallback) }
}

const tick = () => new Promise(resolve => setImmediate(resolve))

test('全部问卷及各种筛选都会先展示数据，再加载总数和完整分页', async () => {
  const cases = [
    { schoolScoped: false, applied: {} },
    { schoolScoped: false, applied: { city: '贵阳市', county: '南明区' } },
    { schoolScoped: false, applied: { realName: '张', schoolName: '实验小学' } },
    { schoolScoped: false, applied: { questionnaireIds: [1] } },
    { schoolScoped: true, applied: {} }
  ]

  for (const scenario of cases) {
    const page = deferred()
    const count = deferred()
    const pageRequests = []
    const countRequests = []
    const vm = createPanel({
      getUnsubmittedPage: params => { pageRequests.push(params); return page.promise },
      getUnsubmittedCount: params => { countRequests.push(params); return count.promise }
    }, scenario.schoolScoped)
    Object.assign(vm.applied, scenario.applied)

    const refresh = vm.refresh()
    assert.equal(pageRequests.length, 1)
    assert.equal(countRequests.length, 0)
    assert.deepEqual(renderedPagination(vm), { showPager: false, fallback: true })

    page.resolve({ rows: [{ questionnaireId: 1, userId: 10 }], hasNext: true, totalKnown: false })
    await refresh
    assert.equal(vm.rows.length, 1)
    assert.equal(countRequests.length, 1)
    const { page: ignoredPage, size: ignoredSize, ...filters } = pageRequests[0]
    assert.equal(JSON.stringify(countRequests[0]), JSON.stringify(filters))
    assert.deepEqual(renderedPagination(vm), { showPager: false, fallback: true })

    count.resolve({ total: 1744 })
    await tick()
    assert.equal(vm.total, 1744)
    assert.equal(vm.totalText, '共 1744 条未答卷记录')
    assert.deepEqual(renderedPagination(vm), { showPager: true, fallback: false })
    vm.$destroy()
  }
})

test('切换筛选后，旧统计和旧页面响应不能覆盖新结果', async () => {
  const pages = []
  const counts = []
  const vm = createPanel({
    getUnsubmittedPage: params => { const request = deferred(); pages.push({ params, ...request }); return request.promise },
    getUnsubmittedCount: params => { const request = deferred(); counts.push({ params, ...request }); return request.promise }
  })

  vm.query.city = '贵阳市'
  vm.search()
  pages[0].resolve({ rows: [{ userId: 1 }], hasNext: true })
  await tick()
  assert.equal(counts.length, 1)

  vm.query.city = '遵义市'
  vm.search()
  counts[0].resolve({ total: 999 })
  await tick()
  assert.equal(vm.totalKnown, false)
  assert.equal(vm.countLoading, true)

  vm.query.city = '安顺市'
  vm.search()
  pages[1].resolve({ rows: [{ userId: 2 }], hasNext: true })
  await tick()
  assert.equal(counts.length, 1)
  pages[2].resolve({ rows: [{ userId: 3 }], hasNext: true })
  await tick()
  assert.equal(counts.length, 2)
  assert.equal(counts[1].params.city, '安顺市')
  counts[1].resolve({ total: 23 })
  await tick()
  assert.equal(vm.rows[0].userId, 3)
  assert.equal(vm.total, 23)
  assert.equal(vm.totalKnown, true)
  vm.$destroy()
})

test('统计期间可以翻页，统计完成后切换每页条数会回到第一页', async () => {
  const count = deferred()
  const pages = []
  let countRequests = 0
  const vm = createPanel({
    getUnsubmittedPage: async params => {
      pages.push(params)
      return { rows: [{ userId: params.page }], hasNext: params.page === 1 }
    },
    getUnsubmittedCount: () => { countRequests += 1; return count.promise }
  })
  await vm.refresh()
  vm.nextPage()
  await tick()
  assert.equal(vm.page, 2)
  assert.equal(pages[1].page, 2)
  assert.equal(vm.rows[0].userId, 2)

  count.resolve({ total: 25 })
  await tick()
  assert.deepEqual(renderedPagination(vm), { showPager: true, fallback: false })
  vm.handlePageSizeChange(20)
  await tick()
  assert.equal(vm.page, 1)
  assert.equal(pages[2].size, 20)
  assert.equal(countRequests, 1)
  vm.$destroy()
})

test('统计完成时若当前页已超出范围，自动重新加载最后一页', async () => {
  const count = deferred()
  const pages = []
  const vm = createPanel({
    getUnsubmittedPage: async params => {
      pages.push(params)
      return { rows: [{ userId: params.page }], hasNext: true }
    },
    getUnsubmittedCount: () => count.promise
  })
  await vm.refresh()
  vm.nextPage()
  await tick()
  count.resolve({ total: 5 })
  await tick()
  assert.equal(vm.page, 1)
  assert.equal(pages.length, 3)
  assert.equal(pages[2].page, 1)
  assert.equal(vm.rows[0].userId, 1)
  vm.$destroy()
})

test('统计失败时保留翻页并可重试，空页也能返回上一页', async () => {
  let countAttempts = 0
  const vm = createPanel({
    getUnsubmittedPage: async () => ({ rows: [], hasNext: false }),
    getUnsubmittedCount: async () => {
      countAttempts += 1
      if (countAttempts === 1) throw new Error('统计失败')
      return { total: 12 }
    }
  })
  vm.page = 2
  await vm.refresh()
  await tick()
  assert.equal(vm.countFailed, true)
  assert.equal(vm.totalText, '统计未答卷总数失败')
  assert.deepEqual(renderedPagination(vm), { showPager: false, fallback: true })
  vm.previousPage()
  await tick()
  assert.equal(vm.page, 1)
  await vm.loadTotal()
  assert.equal(vm.countFailed, false)
  assert.equal(vm.total, 12)
  assert.deepEqual(renderedPagination(vm), { showPager: true, fallback: false })
  vm.$destroy()
})

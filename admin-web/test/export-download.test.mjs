import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import test from 'node:test'
import * as errorMessages from '../../web-shared/errorMessages.mjs'

const require = createRequire(import.meta.url)
const compiler = require('vue-template-compiler')
const babel = require('@babel/core')
const root = resolve(fileURLToPath(new URL('.', import.meta.url)), '../..')

function loadMethods (path, dependencies) {
  const descriptor = compiler.parseComponent(readFileSync(resolve(root, path), 'utf8'))
  const compiled = babel.transformSync(descriptor.script.content, {
    babelrc: false, configFile: false, plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')]
  }).code
  const module = { exports: {} }
  new Function('require', 'module', 'exports', compiled)(id => dependencies[id] || {}, module, module.exports)
  return module.exports.default.methods
}

for (const scenario of [
  { name: '已答卷', path: 'admin-web/src/views/answer/AnswerManage.vue', exportMethod: 'exportAnswers', apiMethod: 'createAnswerExportTask' },
  { name: '未答卷', path: 'admin-web/src/views/answer/UnsubmittedPanel.vue', exportMethod: 'exportUnsubmitted', apiMethod: 'createUnsubmittedExportTask' }
]) {
  test(`${scenario.name}导出先校验下载，失败只提示一次且保留任务`, async () => {
    const events = []
    let fail = false
    let onDownloadError
    let saved = null
    const methods = loadMethods(scenario.path, {
      '@/api/answer': {
        getAnswerExportTask: async () => ({ status: 'SUCCEEDED', downloadToken: 'ticket', fileName: '结果.zip' }),
        answerExportDownloadUrl: () => '/download',
        [scenario.apiMethod]: async () => ({ taskId: 'task' })
      },
      '@/utils/download': { triggerUrlDownload: async (url, onError, fileName) => {
        events.push(['download', url, fileName])
        onDownloadError = onError
        if (fail) throw new Error('下载链接无效或已失效，请重新导出')
      } },
      '@/utils/answerExportTask': {
        clearAnswerExportTask: () => events.push(['clear']),
        saveAnswerExportTask: () => events.push(['save']),
        markAnswerExportReady: () => events.push(['ready']),
        loadAnswerExportState: () => saved,
        isMissingAnswerExportTask: () => false
      },
      '@shared/errorMessages.mjs': errorMessages
    })
    const context = {
      exportTaskOwnerId: () => 'owner', filterParams: () => ({}), appliedParams: () => ({}),
      $message: { error: message => events.push(['error', message]), success: message => events.push(['success', message]) }
    }
    context.waitForExport = methods.waitForExport.bind(context)

    await context.waitForExport('task')
    assert.deepEqual(events, [['ready'], ['download', '/download', '结果.zip']])
    assert.equal(context.downloadTaskId, 'task')

    events.length = 0
    const oldDownloadError = onDownloadError
    onDownloadError()
    assert.deepEqual(events, [['error', '下载失败，请重新导出或稍后重试']])
    assert.equal(context.downloadTaskId, 'task', '下载中断后应保留重新下载入口')

    events.length = 0
    await methods.retryExportDownload.call(context)
    assert.deepEqual(events, [['ready'], ['download', '/download', '结果.zip']])
    assert.equal(context.downloadTaskId, 'task')
    events.length = 0
    oldDownloadError()
    assert.deepEqual(events, [], '旧下载回调不应干扰新的重试')

    fail = true
    await methods[scenario.exportMethod].call(context)
    assert.deepEqual(events, [
      ['save'], ['ready'], ['download', '/download', '结果.zip'], ['error', '下载链接无效或已失效，请重新导出']
    ])
    assert.equal(context.downloadTaskId, 'task')

    events.length = 0
    saved = { taskId: 'task', ready: true }
    context.downloadTaskId = null
    await methods.restoreExportTask.call(context)
    assert.equal(context.downloadTaskId, 'task')
    assert.deepEqual(events, [], '刷新恢复已生成文件时不应重复下载')

    methods.dismissExportDownload.call(context)
    assert.deepEqual(events, [['clear']])
    assert.equal(context.downloadTaskId, null)
  })
}

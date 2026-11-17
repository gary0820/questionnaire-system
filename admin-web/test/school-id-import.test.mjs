import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { runInNewContext } from 'node:vm'
import test from 'node:test'

const source = readFileSync(new URL('../src/utils/examineeImport.js', import.meta.url), 'utf8')
const utils = await import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'))
const require = createRequire(import.meta.url)

test('学校ID补录保留前导零，并识别 CSV 引号', () => {
  assert.equal(utils.parseSchoolIdImportLine('账号,学校ID', 1), null)
  assert.equal(utils.parseSchoolIdImportLine('username,schoolId', 1), null)
  assert.deepEqual(utils.parseSchoolIdImportLine('"principal,01",00123', 2),
    { lineNo: 2, username: 'principal,01', schoolId: '00123' })
  assert.throws(() => utils.parseSchoolIdImportLine('account,', 3), /学校ID不能为空/)
  assert.throws(() => utils.parseSchoolIdImportLine('account,id,extra', 4), /两列/)
})

test('补录跨批次发现冲突并生成完整失败明细', async () => {
  const compiler = require('vue-template-compiler')
  const babel = require('@babel/core')
  const componentText = readFileSync(new URL('../src/views/roster/RosterManage.vue', import.meta.url), 'utf8')
  const script = babel.transformSync(compiler.parseComponent(componentText).script.content, {
    babelrc: false, configFile: false, plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')]
  }).code
  const module = { exports: {} }
  const sent = []
  let errorBlob
  const dependencies = {
    '@/utils/examineeImport': {
      parseSchoolIdImportLine: utils.parseSchoolIdImportLine,
      readExamineeCsv: async (file, callback) => {
        await callback('账号,学校ID', 1)
        for (let i = 0; i < 2000; i++) await callback(`user${i},00${i}`, i + 2)
        await callback('user0,冲突编码', 2002)
      }
    },
    '@/api/user': { importSchoolIds: async rows => { sent.push(rows); return { updated: rows.length, errors: [] } } },
    '@shared/errorMessages.mjs': { displayErrorMessage: error => error.message, safeUserMessage: message => message }
  }
  runInNewContext(script, {
    module, exports: module.exports, process: { env: {} }, Blob,
    URL: { createObjectURL: blob => { errorBlob = blob; return 'blob:errors' }, revokeObjectURL () {} },
    require: name => dependencies[name] || {}
  })
  let result
  const vm = {
    schoolIdErrorFileUrl: '',
    $refs: { schoolIdImportDlg: { setResult: value => { result = value } } },
    loadData () {}
  }
  await module.exports.default.methods.doSchoolIdImport.call(vm, {})
  assert.equal(sent.length, 1)
  assert.equal(sent[0].length, 2000)
  assert.equal(sent[0][0].schoolId, '000')
  assert.equal(result.success, 2000)
  assert.equal(result.failed, 1)
  assert.equal(result.errorFileUrl, 'blob:errors')
  assert.match(await errorBlob.text(), /2002.*user0.*账号重复且学校ID不一致/)
})

test('旧名单格式仍可导入，新格式支持学校ID', () => {
  const oldRow = utils.parseExamineeImportLine('user,pwd,姓名,student_primary,学校,五年级', 2)
  assert.equal(oldRow.schoolId, '')
  const newRow = utils.parseExamineeImportLine('user,pwd,姓名,student_primary,学校,五年级,市,区,00123', 3)
  assert.equal(newRow.schoolId, '00123')
})

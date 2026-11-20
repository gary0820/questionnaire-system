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

test('新名单格式必须包含学校ID', () => {
  assert.throws(() => utils.parseExamineeImportLine(
    'user,pwd,姓名,student_primary,学校,五年级', 2), /9 列/)
  const newRow = utils.parseExamineeImportLine(
    'user,pwd,姓名,student_primary,学校,五年级,市,区,00123', 3)
  assert.equal(newRow.schoolId, '00123')
})

test('名单导入会清掉学校名称中的换行和制表符', () => {
  const row = utils.parseExamineeImportLine(
    'user,pwd,姓名,student_primary,"关岭布依族苗族自治县\n永宁镇尧上小学",五年级,安顺\t市,关岭\n县,37\t38',
    2)
  assert.equal(row.schoolName, '关岭布依族苗族自治县永宁镇尧上小学')
  assert.equal(row.city, '安顺市')
  assert.equal(row.county, '关岭县')
  assert.equal(row.schoolId, '3738')
})

test('流式读取不会把引号内的换行拆成两行', async () => {
  const csv = '账号,密码,姓名,角色码,学校,年级,市,区,学校ID\r\n'
    + 'user,pwd,姓名,student_primary,"关岭布依族苗族自治县\r\n永宁镇尧上小学",五年级,安顺市,关岭县,3738\r\n'
    + 'user2,pwd,姓名,student_primary,第二小学,五年级,安顺市,关岭县,3739\r\n'
  const lines = []
  await utils.readExamineeCsv(new Blob([csv]), (line, lineNo) => {
    lines.push({ line, lineNo })
  }, { chunkSize: 7 })
  assert.equal(lines.length, 3)
  assert.equal(lines[1].lineNo, 2)
  assert.equal(lines[2].lineNo, 4)
  assert.equal(utils.parseExamineeImportLine(lines[1].line, lines[1].lineNo).schoolName,
    '关岭布依族苗族自治县永宁镇尧上小学')
})

test('后台账号机构树完整显示名称且不拼接编码', () => {
  const userPage = readFileSync(new URL('../src/views/sysuser/SysUserManage.vue', import.meta.url), 'utf8')
  const rolePage = readFileSync(new URL('../src/views/sysrole/SysRoleManage.vue', import.meta.url), 'utf8')
  assert.doesNotMatch(userPage, /displayName: `\$\{org\.name\} \[\$\{org\.code\}\]`/)
  assert.doesNotMatch(userPage, /label: 'displayName'/)
  assert.match(userPage, /label: 'name'/)
  assert.match(userPage, /\.el-tree-node__label/)
  assert.match(rolePage, /displayName/)
})

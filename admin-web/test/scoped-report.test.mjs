import assert from 'node:assert/strict'
import test from 'node:test'
import { withReportRowKeys } from '../src/utils/reportRows.mjs'

test('跨区县同名学校按精确机构ID区分，重新排序不改变行键', () => {
  const rows = [
    { orgId: '9007199254740993', area: '甲市 / 甲县 / 中心小学' },
    { orgId: '9007199254740995', area: '甲市 / 乙县 / 中心小学' }
  ]
  const result = withReportRowKeys(rows)
  assert.notEqual(result[0]._key, result[1]._key)
  assert.equal(result[0]._key, 'org:9007199254740993')
  assert.equal(withReportRowKeys([...rows].reverse())[1]._key, result[0]._key)
  assert.equal(rows[0]._key, undefined)
})

test('管理员地区树继续按完整市州/区县归属区分，不改动原始数据', () => {
  const rows = [
    { area: '甲市', children: [{ area: '城关区', total: 2 }] },
    { area: '乙市', children: [{ area: '城关区', total: 3 }] }
  ]
  const result = withReportRowKeys(rows)
  assert.equal(result[0]._key, '甲市:0')
  assert.notEqual(result[0].children[0]._key, result[1].children[0]._key)
  assert.equal(result[1].children[0].total, 3)
  assert.equal(rows[0].children[0]._key, undefined)
})

test('空明细与带学校子行均安全处理', () => {
  assert.deepEqual(withReportRowKeys(null), [])
  assert.equal(withReportRowKeys([{ area: '甲市', children: [{ orgId: '123', area: '学校' }] }])[0].children[0]._key,
    'org:123')
})

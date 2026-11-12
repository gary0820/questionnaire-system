import assert from 'node:assert/strict'
import test from 'node:test'
import { mergeMenuSelection, selectedLeafMenuIds } from '../src/utils/menuTreeSelection.mjs'

const menus = [{
  id: '30000',
  children: [{
    id: '7',
    children: [{ id: '701', children: [] }, { id: '702', children: [] }]
  }]
}]

test('权限回填只设置叶子，目录和半选页面不会被级联成全选', () => {
  assert.deepEqual(selectedLeafMenuIds(menus, ['30000', '7', '701']), ['701'])
  assert.deepEqual(selectedLeafMenuIds(menus, ['30000', '7', '701', '702']), ['701', '702'])
})

test('保存时合并已勾选和半选节点并去重', () => {
  assert.deepEqual(mergeMenuSelection(['701'], ['30000', '7', '701']), ['701', '30000', '7'])
})

import assert from 'node:assert/strict'
import test from 'node:test'
import { applyMenuCheck } from '../src/utils/menuTreeSelection.mjs'

const menus = [{
  id: '30000',
  children: [{
    id: '7',
    children: [{ id: '701', children: [] }, { id: '702', children: [] }]
  }]
}]

test('只勾选答卷管理时不会自动授权下面的按钮', () => {
  assert.deepEqual(applyMenuCheck(menus, [], '7', true), ['30000', '7'])
})

test('勾选按钮时自动补父目录，但不会勾选未选择的其他按钮', () => {
  assert.deepEqual(applyMenuCheck(menus, [], '701', true), ['30000', '7', '701'])
})

test('取消页面时同步移除其按钮，取消单个按钮时保留页面', () => {
  assert.deepEqual(applyMenuCheck(menus, ['30000', '7', '701', '702'], '7', false), [])
  assert.deepEqual(applyMenuCheck(menus, ['30000', '7', '701', '702'], '702', false), ['30000', '7', '701'])
})

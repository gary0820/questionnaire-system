import assert from 'node:assert/strict'
import test from 'node:test'
import { completionRate, completionRateText } from '../src/utils/reportRate.mjs'

test('完成率正常换算并最多显示 100%', () => {
  assert.equal(completionRate(7, 10), 70)
  assert.equal(completionRate(12, 10), 100)
  assert.equal(completionRateText(12, 10), '100%')
})

test('零分母与极小完成率的展示口径', () => {
  assert.equal(completionRate(1, 0), 0)
  assert.equal(completionRateText(0, 10), '0%')
  assert.equal(completionRateText(1, 100000), '<0.1%')
})

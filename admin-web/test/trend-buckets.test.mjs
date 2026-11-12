import test from 'node:test'
import assert from 'node:assert/strict'
import { buildAdaptiveTrend } from '../src/utils/trendBuckets.mjs'

test('two-year hourly points switch to continuous month buckets', () => {
  const result = buildAdaptiveTrend([
    { time: '2024-11-03 09:00', count: 2 },
    { time: '2026-11-02 21:00', count: 8 }
  ])

  assert.equal(result.unit, 'month')
  assert.equal(result.points[0].time, '2024-11')
  assert.equal(result.points.at(-1).time, '2026-11')
  assert.equal(result.points.length, 25)
  assert.equal(result.points[0].count, 2)
  assert.equal(result.points.at(-1).count, 8)
  assert.equal(result.points[1].count, 0)
})

test('ten-day range switches to continuous day buckets', () => {
  const result = buildAdaptiveTrend([
    { time: '2026-11-01 08:00', count: 3 },
    { time: '2026-11-10 18:00', count: 4 }
  ])

  assert.equal(result.unit, 'day')
  assert.equal(result.points.length, 10)
  assert.deepEqual(result.points[1], { time: '2026-11-02', count: 0 })
})

test('short-lived monitoring keeps hour buckets and merges duplicate buckets', () => {
  const result = buildAdaptiveTrend([
    { time: '2026-11-12 10:05', count: 2 },
    { time: '2026-11-12 10:45', count: 3 },
    { time: '2026-11-12 12:00', count: 1 }
  ])

  assert.equal(result.unit, 'hour')
  assert.deepEqual(result.points[0], { time: '2026-11-12 10:00', count: 5 })
  assert.equal(result.points.length, 3)
})

test('long ranges use week buckets and keep empty weeks visible', () => {
  const result = buildAdaptiveTrend([
    { time: '2026-01-01 08:00', count: 1 },
    { time: '2026-07-01 08:00', count: 2 }
  ])

  assert.equal(result.unit, 'week')
  assert.ok(result.points.length > 24)
  assert.equal(result.points[0].count, 1)
  assert.equal(result.points.at(-1).count, 2)
})

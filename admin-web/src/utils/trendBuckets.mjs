const HOUR = 60 * 60 * 1000
const DAY = 24 * HOUR

const UNIT_LABELS = {
  hour: '按小时',
  day: '按天',
  week: '按周',
  month: '按月'
}

/** 按数据跨度选择可读粒度，并补齐中间没有提交的时间桶。 */
export function buildAdaptiveTrend (points) {
  const parsed = normalizePoints(points)
  if (!parsed.length) {
    return { points: [], unit: 'hour', unitLabel: UNIT_LABELS.hour }
  }

  const first = parsed[0].time.getTime()
  const last = parsed[parsed.length - 1].time.getTime()
  const unit = chooseUnit(last - first)
  const counts = new Map()
  for (const point of parsed) {
    const key = bucketKey(point.time, unit)
    counts.set(key, (counts.get(key) || 0) + point.count)
  }

  const result = []
  let cursor = floorToBucket(parsed[0].time, unit)
  const end = floorToBucket(parsed[parsed.length - 1].time, unit)
  while (cursor.getTime() <= end.getTime() && result.length < 2000) {
    const key = bucketKey(cursor, unit)
    result.push({ time: key, count: counts.get(key) || 0 })
    cursor = nextBucket(cursor, unit)
  }
  return { points: result, unit, unitLabel: UNIT_LABELS[unit] }
}

function normalizePoints (points) {
  return (points || [])
    .map(point => {
      const time = parseTime(point && point.time)
      const count = Number(point && point.count)
      return time && Number.isFinite(count) ? { time, count } : null
    })
    .filter(Boolean)
    .sort((left, right) => left.time - right.time)
}

function parseTime (value) {
  if (typeof value !== 'string') return null
  const match = value.trim().match(
    /^(\d{4})-(\d{2})-(\d{2})(?:[ T](\d{2}):(\d{2}))?/
  )
  if (!match) return null
  return new Date(
    Number(match[1]),
    Number(match[2]) - 1,
    Number(match[3]),
    Number(match[4] || 0),
    Number(match[5] || 0)
  )
}

function chooseUnit (span) {
  if (span <= 3 * DAY) return 'hour'
  if (span <= 90 * DAY) return 'day'
  if (span <= 365 * DAY) return 'week'
  return 'month'
}

function floorToBucket (time, unit) {
  const result = new Date(time.getTime())
  if (unit === 'hour') {
    result.setMinutes(0, 0, 0)
  } else if (unit === 'day') {
    result.setHours(0, 0, 0, 0)
  } else if (unit === 'week') {
    result.setHours(0, 0, 0, 0)
    result.setDate(result.getDate() - ((result.getDay() + 6) % 7))
  } else {
    result.setDate(1)
    result.setHours(0, 0, 0, 0)
  }
  return result
}

function nextBucket (time, unit) {
  const result = new Date(time.getTime())
  if (unit === 'hour') {
    result.setHours(result.getHours() + 1)
  } else if (unit === 'day') {
    result.setDate(result.getDate() + 1)
  } else if (unit === 'week') {
    result.setDate(result.getDate() + 7)
  } else {
    result.setMonth(result.getMonth() + 1, 1)
  }
  return result
}

function bucketKey (time, unit) {
  if (unit === 'hour') {
    return `${formatDate(time)} ${pad(time.getHours())}:00`
  }
  if (unit === 'day' || unit === 'week') {
    return formatDate(floorToBucket(time, unit))
  }
  return `${time.getFullYear()}-${pad(time.getMonth() + 1)}`
}

function formatDate (time) {
  return `${time.getFullYear()}-${pad(time.getMonth() + 1)}-${pad(time.getDate())}`
}

function pad (value) {
  return String(value).padStart(2, '0')
}

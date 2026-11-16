/**
 * 答卷导出任务的浏览器侧恢复信息。
 *
 * 后端任务保存在 Redis，taskId 才是查询进度的凭据。页面刷新时 Vue 实例状态会丢失，
 * 因此这里只持久化 taskId 和保存时间；真正的进度仍每次从后端实时读取。
 */

export const ANSWER_EXPORT_KIND_SUBMITTED = 'submitted'
export const ANSWER_EXPORT_KIND_UNSUBMITTED = 'unsubmitted'

const TASK_KEY_PREFIX = 'survey:answer-export-task'
const ACTIVE_TAB_KEY = 'survey:answer-manage:active-tab'
const TASK_MAX_AGE = 24 * 60 * 60 * 1000

function storage () {
  try {
    return window.localStorage
  } catch (error) {
    return null
  }
}

function taskKey (kind, ownerId) {
  return `${TASK_KEY_PREFIX}:${kind}:${ownerId || 'anonymous'}`
}

export function saveAnswerExportTask (kind, ownerId, taskId) {
  const target = storage()
  if (!target || !taskId) return
  try {
    target.setItem(taskKey(kind, ownerId), JSON.stringify({
      taskId,
      savedAt: Date.now()
    }))
  } catch (error) {
    // 隐私模式或存储空间不足时静默降级，页面刷新后只是无法自动恢复。
  }
}

export function loadAnswerExportState (kind, ownerId) {
  const target = storage()
  if (!target) return null
  const key = taskKey(kind, ownerId)
  try {
    const raw = target.getItem(key)
    if (!raw) return null
    const saved = JSON.parse(raw)
    const savedAt = Number(saved.savedAt)
    if (!saved.taskId || !Number.isFinite(savedAt)
        || Date.now() - savedAt > TASK_MAX_AGE) {
      target.removeItem(key)
      return null
    }
    return { taskId: saved.taskId, savedAt, ready: saved.ready === true }
  } catch (error) {
    target.removeItem(key)
    return null
  }
}

export function loadAnswerExportTask (kind, ownerId) {
  const saved = loadAnswerExportState(kind, ownerId)
  return saved ? saved.taskId : null
}

/** 文件就绪后保留任务，刷新只恢复重试入口，不自动重复下载。 */
export function markAnswerExportReady (kind, ownerId, taskId) {
  const target = storage()
  if (!target || !taskId) return
  const saved = loadAnswerExportState(kind, ownerId)
  if (saved && saved.taskId !== taskId) return
  try {
    target.setItem(taskKey(kind, ownerId), JSON.stringify({
      taskId,
      savedAt: saved ? saved.savedAt : Date.now(),
      ready: true
    }))
  } catch (error) {
    // 存储不可用时，当前页面仍保留重试入口。
  }
}

export function clearAnswerExportTask (kind, ownerId) {
  const target = storage()
  if (!target) return
  try {
    target.removeItem(taskKey(kind, ownerId))
  } catch (error) {
    // 清理失败不影响后端任务和当前页面。
  }
}

export function loadAnswerManageTab () {
  const target = storage()
  if (!target) return 'submitted'
  try {
    return target.getItem(ACTIVE_TAB_KEY) === 'unsubmitted'
      ? 'unsubmitted'
      : 'submitted'
  } catch (error) {
    return 'submitted'
  }
}

export function saveAnswerManageTab (tab) {
  const target = storage()
  if (!target) return
  try {
    target.setItem(ACTIVE_TAB_KEY, tab === 'unsubmitted' ? 'unsubmitted' : 'submitted')
  } catch (error) {
    // 页签记忆只是体验增强，存储失败不影响主流程。
  }
}

export function isMissingAnswerExportTask (error) {
  const message = error && error.message ? error.message : ''
  return message.indexOf('导出任务不存在') >= 0
    || message.indexOf('导出任务已过期') >= 0
}

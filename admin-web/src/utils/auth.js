// token 的唯一出入口。
// 全工程只有这个文件知道 key 叫什么、存在哪 ——
// 将来要换存储方式（比如改成 sessionStorage、或加密后存），只改这一个文件。

// 与答卷端隔离；不迁移可能属于另一端的旧 survey_token。
const TOKEN_KEY = 'survey_admin_token'

export function getToken () {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken (token) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token)
  }
}

export function removeToken () {
  localStorage.removeItem(TOKEN_KEY)
}

export function hasToken () {
  return !!getToken()
}

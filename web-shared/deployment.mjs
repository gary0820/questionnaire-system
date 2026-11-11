// 两端共用部署约定，普通请求、文件下载、路由和失效跳转必须一致。
export function createDeploymentConfig (nodeEnv, apiBase, publicPath = '/') {
  const routerMode = nodeEnv === 'production' ? 'hash' : 'history'
  const base = publicPath.replace(/\/+$/, '') + '/'
  return {
    apiBase: (apiBase || '/api').replace(/\/+$/, ''),
    routerMode,
    loginUrl: base + (routerMode === 'hash' ? '#/login' : 'login')
  }
}

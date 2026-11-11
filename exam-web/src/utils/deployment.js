import { createDeploymentConfig } from '@shared/deployment.mjs'

export const { apiBase, routerMode, loginUrl } = createDeploymentConfig(
  process.env.NODE_ENV,
  process.env.VUE_APP_API_BASE,
  process.env.BASE_URL
)

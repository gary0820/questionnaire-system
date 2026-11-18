import request from '@/utils/request'

/** 当前账号数据范围内的机构树（省市县校均按角色范围裁剪）。 */
export function listScopedOrgs () {
  return request.get('/org/tree')
}

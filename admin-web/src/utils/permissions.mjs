// 只消费后端权限清单，不在浏览器维护另一份角色到权限映射。
export function hasPermission (user, permission) {
  return !!user && !user.mustChangePassword && Array.isArray(user.permissions) &&
    (user.permissions.includes('*:*:*') || user.permissions.includes(permission))
}

export function canAccess (user, meta = {}) {
  if (!user || user.mustChangePassword) return false
  return !meta.permission || hasPermission(user, meta.permission)
}

/** 学校管理员只管理自己的学校，地区与学校筛选由后端数据范围固定。 */
export function isSchoolAdmin (user) {
  return !!user && user.roleKey === 'school_admin'
}

// 只消费后端权限清单，不在浏览器维护另一份角色到权限映射。
export function hasPermission (user, permission) {
  return !!user && !user.mustChangePassword && Array.isArray(user.permissions) &&
    user.permissions.includes(permission)
}

export function canAccess (user, meta = {}) {
  if (!user || user.mustChangePassword) return false
  if (meta.roles && !meta.roles.includes(user.role)) return false
  return !meta.permission || hasPermission(user, meta.permission)
}

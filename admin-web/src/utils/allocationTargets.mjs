export function resolveAllocationOrgType (role) {
  if (!role) return 'school'
  const key = String(role.roleKey || '').toLowerCase()
  const name = String(role.roleName || '')
  if (key === 'school_admin' || key.includes('school') || name.includes('学校')) return 'school'
  if (key.includes('county') || key.includes('district') || name.includes('区县') || name.includes('县级')) return 'county'
  if (key.includes('city') || name.includes('市')) return 'city'
  return 'school'
}

export function allocationOrgTypeLabel (type) {
  return ({ school: '学校', county: '区县', city: '市州' })[type] || '机构'
}

export function activeOrgIdsByType (orgs, type) {
  return (orgs || [])
    .filter(org => org.status === 1 && org.type === type)
    .map(org => org.id)
}

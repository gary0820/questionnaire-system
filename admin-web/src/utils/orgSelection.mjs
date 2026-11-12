export function normalizeOrgSelection (orgs, selectedIds) {
  const selected = new Set((selectedIds || []).map(String))
  const byId = new Map((orgs || []).map(org => [String(org.id), org]))
  return Array.from(selected)
    .filter(id => {
      let current = byId.get(id)
      const seen = new Set()
      while (current && current.parentId != null && seen.add(String(current.id))) {
        if (selected.has(String(current.parentId))) return false
        current = byId.get(String(current.parentId))
      }
      return true
    })
    .sort()
}

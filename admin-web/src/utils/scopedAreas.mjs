export function buildScopedAreaOptions (orgs) {
  const cities = new Map()
  for (const org of orgs || []) {
    if (org && org.type === 'city') {
      cities.set(String(org.id), {
        value: org.name,
        label: org.name,
        children: []
      })
    }
  }
  for (const org of orgs || []) {
    if (!org || org.type !== 'county') continue
    const city = cities.get(String(org.parentId))
    if (city) city.children.push({ value: org.name, label: org.name })
  }
  return Array.from(cities.values())
}

export function resolveScopedOrgLevel (orgs) {
  const list = (orgs || []).filter(Boolean)
  const cityCount = list.filter(org => org.type === 'city').length
  if (list.some(org => org.type === 'province') || cityCount > 1) return 'province'
  if (cityCount === 1) return 'city'
  if (list.some(org => org.type === 'county')) return 'county'
  if (list.some(org => org.type === 'school')) return 'school'
  return ''
}

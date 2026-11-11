// 学校以机构ID作稳定行键；管理员市州/区县树保留原有地区键。
export function withReportRowKeys (rows) {
  return (rows || []).map((row, index) => ({
    ...row,
    _key: row.orgId != null ? 'org:' + row.orgId : row.area + ':' + index,
    children: (row.children || []).map(child => ({
      ...child,
      _key: child.orgId != null ? 'org:' + child.orgId : row.area + '/' + child.area
    }))
  }))
}

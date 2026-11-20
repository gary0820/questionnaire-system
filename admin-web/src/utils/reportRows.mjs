// 学校优先用机构ID，其次用原始学校ID作稳定行键；地区树保留地区键。
export function withReportRowKeys (rows) {
  return (rows || []).map((row, index) => ({
    ...row,
    _key: row.orgId != null ? 'org:' + row.orgId
        : row.schoolId != null ? 'schoolId:' + row.schoolId
          : row.area + ':' + index,
    children: (row.children || []).map(child => ({
      ...child,
      _key: child.orgId != null ? 'org:' + child.orgId
        : child.schoolId != null ? 'schoolId:' + child.schoolId
          : row.area + '/' + child.area
    }))
  }))
}

function idKey (id) {
  return id === null || id === undefined ? '' : String(id)
}

/**
 * el-tree 非严格模式下，目录节点会自动级联勾选全部子节点。
 * 回填权限时只设置叶子节点，让组件根据叶子重新计算目录的选中和半选状态。
 */
export function selectedLeafMenuIds (menus, selectedIds) {
  const selected = new Set((selectedIds || []).map(idKey))
  const leaves = []

  const visit = nodes => {
    for (const node of nodes || []) {
      const children = Array.isArray(node.children) ? node.children : []
      if (children.length) {
        visit(children)
      } else if (selected.has(idKey(node.id))) {
        leaves.push(node.id)
      }
    }
  }

  visit(menus)
  return leaves
}

/** 半选目录仍保存到角色关系表，负责侧栏展示和页面访问；按钮权限由已勾选叶子决定。 */
export function mergeMenuSelection (checkedIds, halfCheckedIds) {
  const merged = new Map()
  for (const id of [...(checkedIds || []), ...(halfCheckedIds || [])]) {
    const key = idKey(id)
    if (key) merged.set(key, id)
  }
  return [...merged.values()]
}

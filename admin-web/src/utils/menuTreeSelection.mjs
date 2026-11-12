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

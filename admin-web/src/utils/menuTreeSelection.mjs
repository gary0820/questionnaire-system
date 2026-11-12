function idKey (id) {
  return id === null || id === undefined ? '' : String(id)
}

function buildMenuIndex (menus) {
  const index = new Map()
  const order = []

  const visit = (nodes, parentKey) => {
    for (const node of nodes || []) {
      const key = idKey(node.id)
      index.set(key, { node, parentKey })
      order.push(key)
      const children = Array.isArray(node.children) ? node.children : []
      if (children.length) visit(children, key)
    }
  }

  visit(menus, null)
  return { index, order }
}

function orderedSelectedIds (menuIndex, selected) {
  return menuIndex.order
    .filter(key => selected.has(key))
    .map(key => menuIndex.index.get(key).node.id)
}

function removeDescendants (menuIndex, selected, parentKey) {
  for (const [key, entry] of menuIndex.index.entries()) {
    if (entry.parentKey === parentKey) {
      selected.delete(key)
      removeDescendants(menuIndex, selected, key)
    }
  }
}

function hasSelectedDescendant (menuIndex, selected, parentKey) {
  for (const [key, entry] of menuIndex.index.entries()) {
    if (entry.parentKey === parentKey) {
      if (selected.has(key) || hasSelectedDescendant(menuIndex, selected, key)) return true
    }
  }
  return false
}

/**
 * 菜单树使用严格勾选：页面与按钮独立授权。
 *
 * 勾选任意节点时只补祖先，保证页面能出现在菜单树中；不会勾选子按钮。
 * 取消页面或目录时同步移除其全部子孙，避免遗留按钮反向把页面重新补回来。
 */
export function applyMenuCheck (menus, selectedIds, nodeId, checked) {
  const menuIndex = buildMenuIndex(menus)
  const selected = new Set((selectedIds || []).map(idKey).filter(key => menuIndex.index.has(key)))
  const key = idKey(nodeId)
  if (!menuIndex.index.has(key)) return orderedSelectedIds(menuIndex, selected)

  if (checked) {
    selected.add(key)
    let parentKey = menuIndex.index.get(key).parentKey
    while (parentKey) {
      selected.add(parentKey)
      parentKey = menuIndex.index.get(parentKey).parentKey
    }
  } else {
    selected.delete(key)
    removeDescendants(menuIndex, selected, key)
    let parentKey = menuIndex.index.get(key).parentKey
    while (parentKey) {
      if (!hasSelectedDescendant(menuIndex, selected, parentKey)) selected.delete(parentKey)
      parentKey = menuIndex.index.get(parentKey).parentKey
    }
  }

  return orderedSelectedIds(menuIndex, selected)
}

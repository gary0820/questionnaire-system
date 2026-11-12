function joinMenuPath (parentPath, relative) {
  return [parentPath.replace(/\/$/, ''), relative].filter(Boolean).join('/')
}

function flattenMenus (menus, parentPath = '') {
  const result = []
  for (const menu of menus || []) {
    if (!menu || menu.visible === 0 || menu.type === 'F') {
      if (menu && menu.children) result.push(...flattenMenus(menu.children, parentPath))
      continue
    }
    const joined = joinMenuPath(parentPath, menu.path || '')
    if (menu.type === 'C') result.push({ menu, path: joined })
    if (menu.children && menu.children.length) result.push(...flattenMenus(menu.children, joined))
  }
  return result
}

function buildSidebarItems (menus, parentPath = '') {
  const result = []
  for (const menu of menus || []) {
    if (!menu || menu.visible === 0 || menu.type === 'F') {
      if (menu && menu.children) result.push(...buildSidebarItems(menu.children, parentPath))
      continue
    }
    const joined = joinMenuPath(parentPath, menu.path || '')
    if (menu.type === 'M') {
      const children = buildSidebarItems(menu.children, joined)
      if (children.length) {
        result.push({
          id: menu.id,
          title: menu.name,
          icon: menu.icon || 'el-icon-menu',
          index: 'category-' + menu.id,
          children
        })
      }
      continue
    }
    if (menu.type === 'C') {
      const path = '/' + joined.replace(/^\/+/, '')
      result.push({
        id: menu.id,
        title: menu.name,
        icon: menu.icon || 'el-icon-menu',
        path,
        index: path
      })
    }
  }
  return result
}

export function buildSidebarMenus (menus) {
  return buildSidebarItems(menus)
}

export function flattenMenuItems (menus) {
  return flattenMenus(menus).filter(item => item.menu.type === 'C').map(item => ({
    path: '/' + item.path.replace(/^\/+/, ''),
    title: item.menu.name,
    icon: item.menu.icon || 'el-icon-menu'
  }))
}

export function flattenRouteMenus (menus) {
  return flattenMenus(menus).filter(item => item.menu.type === 'C')
}

export function buildMenuRouteDefinitions (menus, allowedComponents) {
  return flattenRouteMenus(menus)
    .filter(item => allowedComponents && allowedComponents.includes(item.menu.component))
    .map(item => ({
      path: item.path.replace(/^\/+/, ''),
      name: 'Menu_' + item.menu.id,
      componentName: item.menu.component,
      meta: {
        title: item.menu.name,
        icon: item.menu.icon || 'el-icon-menu',
        permission: item.menu.permission,
        menuId: item.menu.id
      }
    }))
}

/** 动态路由只需在菜单结构、路由或权限变化时重建。 */
export function menuRoutesSignature (menus) {
  return JSON.stringify(flattenRouteMenus(menus).map(item => [
    item.menu.id,
    item.path,
    item.menu.name,
    item.menu.component,
    item.menu.permission,
    item.menu.icon
  ]))
}

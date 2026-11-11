import store from '@/store'
import { hasPermission } from '@/utils/permissions.mjs'

// 权限变化时也更新显示；接口仍必须独立校验，不能依赖按钮隐藏。
export default {
  inserted (el, binding) {
    const update = () => {
      el.style.display = hasPermission(store.state.user, binding.value) ? '' : 'none'
    }
    update()
    el.__permissionUnwatch = store.watch(state => state.user, update, { deep: true })
  },
  update (el, binding) {
    el.style.display = hasPermission(store.state.user, binding.value) ? '' : 'none'
  },
  unbind (el) {
    if (el.__permissionUnwatch) el.__permissionUnwatch()
  }
}

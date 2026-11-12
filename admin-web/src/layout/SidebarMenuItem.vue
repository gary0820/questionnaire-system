<template>
  <el-submenu v-if="hasChildren" :index="item.index">
    <template slot="title">
      <i :class="item.icon"></i>
      <span slot="title">{{ item.title }}</span>
    </template>
    <sidebar-menu-item v-for="child in item.children" :key="child.id" :item="child" />
  </el-submenu>

  <el-menu-item v-else :index="item.path">
    <i :class="item.icon"></i>
    <span slot="title">{{ item.title }}</span>
  </el-menu-item>
</template>

<script>
export default {
  name: 'SidebarMenuItem',

  props: {
    item: { type: Object, required: true }
  },

  computed: {
    hasChildren () {
      return Array.isArray(this.item.children) && this.item.children.length > 0
    }
  }
}
</script>

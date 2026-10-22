<template>
  <el-tag :type="config[1]" :size="size" disable-transitions>{{ config[0] }}</el-tag>
</template>

<script>
/**
 * 状态标签：把"数字 → 文案 + 颜色"的映射收在一个地方
 *
 * 用法：<status-tag :value="row.status" :map="{1:['启用','success'], 0:['停用','info']}" />
 *
 * 为什么不让各页自己写 v-if：
 * 一个"启停状态"在列表页、详情页、导出说明里各写一遍，
 * 迟早出现"列表显示启用、详情显示正常"这种同值不同词的问题，
 * 对账时排查起来极其费劲。
 */
export default {
  name: 'StatusTag',

  props: {
    value: { type: [Number, String, Boolean], default: '' },
    /** { 值: [文案, tag type] } */
    map: { type: Object, required: true },
    size: { type: String, default: 'small' }
  },

  computed: {
    config () {
      const hit = this.map[this.value]
      if (hit) return hit
      // 未配置的值不要静默显示空标签 —— 显示原值，方便发现"漏配了一种状态"
      return [String(this.value), 'info']
    }
  }
}
</script>

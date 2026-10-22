<template>
  <el-cascader
    :value="path"
    :options="options"
    :props="cascaderProps"
    :placeholder="placeholder"
    :disabled="disabled"
    :clearable="clearable"
    class="area-cascader"
    @change="onChange"
  />
</template>

<script>
/**
 * 市 / 区县 两级选择
 *
 * 库里存的是 exam_user.city 和 exam_user.county **两个独立列**（自由文本），
 * 不是行政编码。所以这里只负责"选出来两个字符串"，不做编码映射 ——
 * 编码映射属于后端字典的事，前端硬编码一份迟早和库里的写法对不上
 * （"黔东南州" vs "黔东南苗族侗族自治州" 就能让报表分裂成两行）。
 *
 * options 由页面从接口取：
 *   [{ value: '贵阳市', label: '贵阳市', children: [{ value: '南明区', label: '南明区' }] }]
 *
 * checkStrictly: 允许只选到市（校级账号可能只填到市一级），
 * 不许只选区县（没有市就没法归口统计）。
 */
export default {
  name: 'AreaCascader',

  props: {
    city: { type: String, default: '' },
    county: { type: String, default: '' },
    options: { type: Array, default: () => [] },
    placeholder: { type: String, default: '请选择市 / 区县' },
    disabled: { type: Boolean, default: false },
    clearable: { type: Boolean, default: true }
  },

  computed: {
    path () {
      if (!this.city) return []
      return this.county ? [this.city, this.county] : [this.city]
    },

    cascaderProps () {
      return {
        value: 'value',
        label: 'label',
        children: 'children',
        checkStrictly: true,
        emitPath: true
      }
    }
  },

  methods: {
    onChange (value) {
      const list = Array.isArray(value) ? value : []
      this.$emit('update:city', list[0] || '')
      this.$emit('update:county', list[1] || '')
      this.$emit('change', { city: list[0] || '', county: list[1] || '' })
    }
  }
}
</script>

<style scoped>
.area-cascader {
  width: 100%;
}
</style>

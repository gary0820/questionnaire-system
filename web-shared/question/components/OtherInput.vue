<template>
  <el-input
    :value="value"
    size="small"
    class="other-input"
    :placeholder="placeholder"
    :disabled="disabled"
    :maxlength="maxlength"
    @input="$emit('input', $event)"
    @click.native.stop
  />
</template>

<script>
/**
 * 「其他」选项后面的补充输入框
 *
 * 为什么不直接在父组件里写 <el-input>：
 * 单选和多选两处都要用，而且都要挂 @click.stop ——
 * 点输入框时如果事件冒泡到 el-radio 的 label 上，会把"其他"这个选项反选掉，
 * 表现为"打字打到一半选项自己弹开"。这个坑收在组件里，只踩一次。
 */
export default {
  name: 'OtherInput',

  props: {
    value: { type: String, default: '' },
    placeholder: { type: String, default: '请填写具体内容' },
    disabled: { type: Boolean, default: false },
    maxlength: { type: Number, default: 100 }
  }
}
</script>

<style scoped>
.other-input {
  width: 240px;
  max-width: 100%;
  display: inline-block;
}

@media (max-width: 640px) {
  .other-input {
    width: 100%;
  }
  .other-input ::v-deep .el-input__inner {
    font-size: 16px;
  }
}
</style>

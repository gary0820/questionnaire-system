<template>
  <div class="q-scale">
    <el-radio-group :value="modelValue" :disabled="disabled" class="q-scale__group" @input="onPick">
      <el-radio
        v-for="opt in question.options"
        :key="opt.key"
        :label="opt.key"
        border
        class="q-scale__item"
      >
        {{ opt.label }}
      </el-radio>
    </el-radio-group>
  </div>
</template>

<script>
/**
 * 量表题（q_type = 3）
 *
 * 和单选题的唯一区别是**排列方式和视觉**：横排等宽、隐藏小圆点（变成分段按钮）。
 * 语义上仍是"从一组序数选项里选一个"，所以答案值形态与单选一致：String。
 *
 * ⚠️ 不设默认值。量表题预选中间项会明显引导作答（考生懒得读题直接过），
 * 这批数据的效度就废了 —— 宁可留空让他必须点一下。
 */
export default {
  name: 'ScaleQuestion',

  props: {
    question: { type: Object, required: true },
    value: { type: [String, Number], default: null },
    disabled: { type: Boolean, default: false }
  },

  computed: {
    modelValue () {
      return this.value === undefined || this.value === null ? '' : String(this.value)
    }
  },

  methods: {
    onPick (key) {
      this.$emit('input', key)
    }
  }
}
</script>

<style scoped>
.q-scale {
  padding-left: 28px;
}

.q-scale__group {
  width: 100%;
  font-size: 0;
  margin: 0 -4px;
}

/* 等宽分段按钮：项数少时也不至于挤成一小撮 */
.q-scale__item {
  display: inline-block;
  vertical-align: top;
  box-sizing: border-box;
  width: calc(33.333% - 8px);
  min-width: 96px;
  margin: 0 4px 8px;
  height: auto;
  padding: 10px 8px;
  white-space: normal;
}

/* 量表不需要小圆点，靠边框和文字颜色表达选中 */
.q-scale__item ::v-deep .el-radio__input {
  display: none;
}

.q-scale__item ::v-deep .el-radio__label {
  padding-left: 0;
  text-align: center;
  white-space: normal;
  line-height: 1.4;
  font-size: 13px;
}

/* 只读详情使用 disabled 态，Element 默认会把已选项也变灰；这里必须保留明确的选中视觉。 */
.q-scale__item.is-checked,
.q-scale__item.is-checked.is-disabled {
  border-color: #409eff;
  background: #ecf5ff;
  box-shadow: 0 0 0 1px #409eff inset;
}

.q-scale__item.is-checked ::v-deep .el-radio__label,
.q-scale__item.is-checked.is-disabled ::v-deep .el-radio__label {
  color: #409eff;
  font-weight: 600;
}

/* 手机上两项一行，避免文字被压成竖排 */
@media (max-width: 640px) {
  .q-scale {
    padding-left: 0;
  }
  .q-scale__item {
    width: calc(50% - 8px);
    min-width: 0;
    padding: 11px 6px;
  }
}

@media (max-width: 480px) {
  /* 窄屏一项一行，避免按钮只占半行、右侧留出难以理解的空白。 */
  .q-scale__item {
    width: calc(100% - 8px);
  }
}
</style>

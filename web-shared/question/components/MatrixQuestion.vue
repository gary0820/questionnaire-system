<template>
  <div class="q-matrix">
    <table class="qm-table qm-desktop">
      <thead>
        <tr>
          <th class="qm-corner"></th>
          <th v-for="col in cols" :key="col.key" class="qm-col">
            {{ col.label }}
          </th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in rows" :key="row.key">
          <th class="qm-row-label">{{ row.label }}</th>
          <td v-for="col in cols" :key="col.key" class="qm-cell">
            <el-radio
              :label="col.key"
              :value="rowValue(row.key)"
              :disabled="disabled"
              class="qm-radio"
              @input="onPick(row.key, col.key)"
            />
          </td>
        </tr>
      </tbody>
    </table>

    <!-- 手机上把二维表改成逐行卡片：列标题直接显示在选项里，不需要横向拖动表格。 -->
    <div class="qm-mobile">
      <div v-for="row in rows" :key="row.key" class="qm-mobile-row">
        <div class="qm-mobile-label">{{ row.label }}</div>
        <el-radio-group :value="rowValue(row.key)" :disabled="disabled" class="qm-mobile-options"
          @input="onPick(row.key, $event)">
          <el-radio v-for="col in cols" :key="col.key" :label="col.key" class="qm-mobile-option">
            {{ col.label }}
          </el-radio>
        </el-radio-group>
      </div>
    </div>

    <p v-if="!rows.length || !cols.length" class="qm-empty">
      本题的行列配置为空，请联系管理员检查题库。
    </p>
  </div>
</template>

<script>
/**
 * 矩阵题（q_type = 5）
 *
 * 答案值形态：Object<rowKey, colKey>，如 {"r1":"A","r2":"C"}。
 *
 * 为什么不用数组：数组丢掉"哪一行选了哪个"，统计时无法按行出分布。
 * ⚠️ 这个形态决定了后端统计要按行展开（JSON_KEYS + JSON_EXTRACT），
 *    详见设计文档与组件设计文档「待确认 B」。
 *
 * 用原生 table 而不是 el-table：
 * 矩阵是二维表，行列都要有表头，el-table 的动态列 + 行表头反而要写一堆插槽，
 * 而且固定列宽在题干很长时会错位。原生 table + Element 配色最稳。
 */
export default {
  name: 'MatrixQuestion',

  props: {
    question: { type: Object, required: true },
    value: { type: Object, default: null },
    disabled: { type: Boolean, default: false }
  },

  computed: {
    rows () {
      return (this.question.matrix && this.question.matrix.rows) || []
    },

    cols () {
      return (this.question.matrix && this.question.matrix.cols) || []
    }
  },

  methods: {
    /** 某一行当前选中的列 key；没选返回 '' 让单选框不选中任何一项 */
    rowValue (rowKey) {
      const map = this.value && typeof this.value === 'object' ? this.value : {}
      return map[rowKey] === undefined || map[rowKey] === null ? '' : String(map[rowKey])
    },

    onPick (rowKey, colKey) {
      const next = Object.assign({}, this.value || {})
      next[rowKey] = colKey
      this.$emit('input', next)
    }
  }
}
</script>

<style scoped>
.q-matrix {
  padding-left: 28px;
  overflow-x: auto;
}

.qm-table {
  border-collapse: collapse;
  width: 100%;
  min-width: 480px;
  font-size: 14px;
}

.qm-table th,
.qm-table td {
  border: 1px solid #ebeef5;
  padding: 8px 10px;
  text-align: center;
  vertical-align: middle;
}

.qm-table thead th {
  background: #f5f7fa;
  color: #606266;
  font-weight: 500;
  line-height: 1.5;
}

.qm-corner {
  width: 160px;
}

.qm-row-label {
  text-align: left;
  font-weight: 400;
  color: #303133;
  background: #fafafa;
  line-height: 1.5;
}

.qm-cell {
  width: 90px;
}

/* 隐藏单选框自带的文字，只留圆圈 */
.qm-radio {
  margin-right: 0;
}

.qm-radio ::v-deep .el-radio__label {
  display: none;
}

.qm-empty {
  font-size: 12px;
  color: #f56c6c;
  margin: 8px 0 0;
}

.qm-mobile {
  display: none;
}

@media (max-width: 640px) {
  .q-matrix {
    padding-left: 0;
    overflow-x: visible;
  }
  .qm-desktop {
    display: none;
  }
  .qm-mobile {
    display: block;
  }
  .qm-corner {
    width: 96px;
  }

  .qm-cell {
    width: 56px;
  }
  .qm-mobile-row {
    margin-bottom: 10px;
    padding: 12px;
    border: 1px solid #ebeef5;
    border-radius: 8px;
    background: #fbfcfe;
  }
  .qm-mobile-row:last-child {
    margin-bottom: 0;
  }
  .qm-mobile-label {
    margin-bottom: 4px;
    color: #303133;
    font-size: 14px;
    font-weight: 600;
    line-height: 1.55;
  }
  .qm-mobile-options {
    display: block;
  }
  .qm-mobile-option {
    display: flex;
    align-items: flex-start;
    width: 100%;
    min-height: 36px;
    margin: 0;
    padding: 5px 0;
    white-space: normal;
  }
  .qm-mobile-option ::v-deep .el-radio__label {
    padding-left: 6px;
    font-size: 14px;
    line-height: 1.55;
    white-space: normal;
  }
}
</style>

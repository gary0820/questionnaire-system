<template>
  <div class="q-matrix">
    <table class="qm-table">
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

/*
 * 手机端与电脑端同构：整张表格直接渲染（老大要求「和电脑端一样」）。
 * 适配只做三件事：
 *  1. min-width 从 480px 放开为 max-content —— 行列少的表（是/否）在窄屏
 *     正常收缩占满；行列多的表按内容撑开、靠外层 overflow-x 横向滑动；
 *  2. 内边距/字号收紧，列宽不再写死；
 *  3. 单选圆圈稍小，行高不炸。
 */
@media (max-width: 640px) {
  .q-matrix {
    padding-left: 4px;
    -webkit-overflow-scrolling: touch;
  }
  .qm-table {
    min-width: max-content;
    font-size: 13px;
  }
  .qm-table th,
  .qm-table td {
    padding: 8px 6px;
  }
  .qm-corner {
    width: auto;
  }
  .qm-cell {
    width: auto;
    min-width: 52px;
  }
  .qm-radio ::v-deep .el-radio__label {
    display: none;
  }
  .qm-radio ::v-deep .el-radio__inner {
    width: 16px;
    height: 16px;
  }
}
</style>

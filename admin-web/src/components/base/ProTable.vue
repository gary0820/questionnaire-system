<template>
  <div class="pro-table">
    <div v-if="$slots.toolbar" class="pro-table__toolbar">
      <slot name="toolbar"></slot>
    </div>

    <el-table
      ref="table"
      v-loading="loading"
      :data="data"
      :row-key="rowKey"
      :border="border"
      :stripe="stripe"
      :height="height"
      :max-height="maxHeight"
      :size="tableSize"
      :tree-props="treeProps"
      :default-expand-all="defaultExpandAll"
      element-loading-text="加载中…"
      @selection-change="onSelectionChange"
      @sort-change="onSortChange"
    >
      <el-table-column
        v-if="selection"
        type="selection"
        width="46"
        align="center"
        :selectable="selectable"
        :reserve-selection="!!rowKey"
      />
      <el-table-column
        v-if="index"
        type="index"
        label="#"
        width="64"
        align="center"
        :index="indexMethod"
      />

      <!-- 业务列由页面用 el-table-column 塞进来，组件不预设任何列 -->
      <slot></slot>

      <template slot="empty">
        <slot name="empty">
          <div class="pro-table__empty">{{ emptyText }}</div>
        </slot>
      </template>
    </el-table>

    <div v-if="showPager" class="pro-table__footer">
      <el-pagination
        background
        :current-page="page"
        :page-size="pageSize"
        :page-sizes="pageSizes"
        :total="total"
        :layout="pagerLayout"
        :pager-count="pagerCount"
        @current-change="onCurrentChange"
        @size-change="onPageSizeChange"
      />
    </div>
  </div>
</template>

<script>
/**
 * 表格封装：loading + 序号 + 勾选 + 分页 + 空态
 *
 * 为什么值得封：后台 8 个页面里至少 5 个是"查询栏 + 表格 + 分页 + 操作列"，
 * 裸写 el-table + el-pagination 每页要 40 行样板，而且每页的
 * "翻页要不要重查""切换每页条数后页码要不要重置"都会写得不一样。
 *
 * 分页约定（比组件本身更重要）：
 *   · 父组件用 :page.sync 和 :page-size.sync，翻页只改这两个值
 *   · 切换每页条数时**页码回到第 1 页** —— 否则会停在新条数下不存在的页码上，
 *     表格一片空白，用户以为数据没了
 *
 * ⚠️ prop 名字为什么叫 pageSize 而不是 size：
 *    el-table 自己的尺寸属性就叫 size（small/mini），重名会互相覆盖，
 *    所以表格尺寸叫 tableSize，每页条数叫 pageSize。
 */
export default {
  name: 'ProTable',

  props: {
    data: { type: Array, default: () => [] },
    loading: { type: Boolean, default: false },
    total: { type: Number, default: 0 },

    /** 当前页（.sync） */
    page: { type: Number, default: 1 },
    /** 每页条数（.sync） */
    pageSize: { type: Number, default: 20 },
    pageSizes: { type: Array, default: () => [10, 20, 50, 100] },
    showPager: { type: Boolean, default: true },
    pagerLayout: { type: String, default: 'total, sizes, prev, pager, next, jumper' },
    pagerCount: { type: Number, default: 7 },

    selection: { type: Boolean, default: false },
    selectable: { type: Function, default: null },
    index: { type: Boolean, default: true },
    rowKey: { type: [String, Function], default: '' },
    border: { type: Boolean, default: true },
    stripe: { type: Boolean, default: false },
    height: { type: [Number, String], default: null },
    maxHeight: { type: [Number, String], default: null },
    emptyText: { type: String, default: '暂无数据' },
    /** 表格尺寸：medium / small / mini */
    tableSize: { type: String, default: 'small' },
    treeProps: { type: Object, default: () => ({ children: 'children', hasChildren: 'hasChildren' }) },
    defaultExpandAll: { type: Boolean, default: false }
  },

  methods: {
    onCurrentChange (page) {
      this.$emit('update:page', page)
      this.$emit('page-change', page)
    },

    onPageSizeChange (pageSize) {
      this.$emit('update:pageSize', pageSize)
      // 条数变了，原页码可能越界，强制回第一页
      this.$emit('update:page', 1)
      this.$emit('size-change', pageSize)
    },

    onSelectionChange (rows) {
      this.$emit('selection-change', rows)
    },

    onSortChange (payload) {
      this.$emit('sort-change', payload)
    },

    /** 序号跨页连续：第 2 页第 1 行显示 21 而不是 1 */
    indexMethod (i) {
      return (this.page - 1) * this.pageSize + i + 1
    },

    clearSelection () {
      if (this.$refs.table) this.$refs.table.clearSelection()
    }
  }
}
</script>

<style scoped>
.pro-table {
  background: #fff;
  border-radius: 8px;
  padding: 12px 16px 0;
}

.pro-table__toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}

.pro-table__footer {
  padding: 12px 0;
  text-align: right;
}

.pro-table__footer ::v-deep .el-pagination {
  white-space: normal;
  line-height: 36px;
}

.pro-table__footer ::v-deep .el-pagination__total,
.pro-table__footer ::v-deep .el-pagination__jump {
  white-space: nowrap;
}

.pro-table__empty {
  padding: 28px 0;
  color: #909399;
  font-size: 13px;
}
</style>

<template>
  <div class="query-page">
    <page-header
      title="交卷补投"
      desc="投递 RabbitMQ 失败的交卷消息会暂存在 Redis（ZSET），后台每 3 秒扫描补投，指数退避、20 次后转死信。这里是监控与人工干预入口；正常时列表应为空。"
    />

    <query-bar :loading="loading" @search="search" @reset="reset">
      <el-form-item label="状态">
        <el-select v-model="query.status" size="small" placeholder="全部" style="width: 140px" clearable>
          <el-option label="待补投" value="spool" />
          <el-option label="死信" value="dead" />
        </el-select>
      </el-form-item>
    </query-bar>

    <pro-table
      :data="rows"
      :loading="loading"
      :total="total"
      :page.sync="page"
      :page-size.sync="pageSize"
      row-key="spoolId"
    >
      <template #toolbar>
        <span class="query-page__count">共 {{ total }} 条记录</span>
      </template>

      <el-table-column prop="userId" label="答卷者 ID" width="110" />
      <el-table-column prop="questionnaireId" label="问卷 ID" width="90" align="center" />
      <el-table-column prop="failCount" label="已失败次数" width="100" align="center">
        <template #default="{ row }">
          <el-tag size="mini" :type="row.failCount >= 10 ? 'danger' : 'warning'">{{ row.failCount }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="首次失败时间" width="170">
        <template #default="{ row }">{{ fmtTime(row.firstFailAt) }}</template>
      </el-table-column>
      <el-table-column label="下次补投时间" width="170">
        <template #default="{ row }">{{ row.status === 'dead' ? '—' : fmtTime(row.nextRetryAt) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag size="mini" :type="row.status === 'dead' ? 'danger' : 'info'">
            {{ row.status === 'dead' ? '死信' : '待补投' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button size="mini" type="text" @click="redeliver(row)">重新投递</el-button>
          <el-button
            v-if="row.status !== 'dead'"
            size="mini"
            type="text"
            class="danger"
            @click="moveToDead(row)"
          >转死信</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <empty-state text="暂存队列为空，交卷投递一切正常" />
      </template>
    </pro-table>
  </div>
</template>

<script>
/**
 * 交卷补投
 *
 * 后端链路：Producer 发布确认失败 → Redis ZSET（exam:mq:spool:answer-submit）→
 * 后台定时补投 → 20 次失败转死信 ZSET（exam:mq:dead:answer-submit）。
 * 接口：src/api/answerSpool.js → GET/POST /api/exam/answer-spool。
 */
import PageHeader from '@/components/base/PageHeader.vue'
import QueryBar from '@/components/base/QueryBar.vue'
import ProTable from '@/components/base/ProTable.vue'
import EmptyState from '@/components/base/EmptyState.vue'
import { fetchSpoolList, redeliverSpool, moveSpoolToDead } from '@/api/answerSpool'

export default {
  name: 'AnswerSpoolView',

  components: { PageHeader, QueryBar, ProTable, EmptyState },

  data () {
    return {
      loading: false,
      page: 1,
      pageSize: 10,
      query: { status: '' },
      rows: [],
      total: 0
    }
  },

  watch: {
    page () {
      this.load()
    },
    pageSize () {
      this.page = 1
      this.load()
    }
  },

  created () {
    this.load()
  },

  methods: {
    async load () {
      this.loading = true
      try {
        const data = await fetchSpoolList({
          status: this.query.status || undefined,
          page: this.page,
          size: this.pageSize
        })
        this.rows = data.rows
        this.total = data.total
      } finally {
        this.loading = false
      }
    },

    search () {
      this.page = 1
      this.load()
    },

    reset () {
      this.query = { status: '' }
      this.page = 1
      this.load()
    },

    async redeliver (row) {
      try {
        await this.$confirm(`立即重新投递答卷者 ${row.userId} 的交卷消息？`, '重新投递', { type: 'warning' })
      } catch (e) {
        return
      }
      // 失败场景（BIZ_ERROR：MQ 仍不可达已重新排队）拦截器已提示，这里兜底刷新即可
      await redeliverSpool(row.spoolId).catch(() => {})
      this.$message.success('已处理')
      this.load()
    },

    async moveToDead (row) {
      try {
        await this.$confirm(`将答卷者 ${row.userId} 的交卷消息转入死信？转死后不再自动补投。`, '转死信', { type: 'warning' })
      } catch (e) {
        return
      }
      await moveSpoolToDead(row.spoolId).catch(() => {})
      this.$message.success('已处理')
      this.load()
    },

    fmtTime (ts) {
      if (!ts) return '—'
      const d = new Date(ts)
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
    }
  }
}
</script>

<template>
  <div class="query-page">
    <page-header title="交卷补投" />

    <query-bar :loading="loading" @search="search" @reset="reset">
      <el-form-item label="状态">
        <el-select v-model="query.status" size="small" placeholder="全部" style="width: 140px" clearable>
          <el-option label="待补投" value="spool" />
          <el-option label="处理中" value="processing" />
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

      <el-table-column label="答卷者 ID" width="110">
        <template #default="{ row }">{{ row.userId == null ? '—' : row.userId }}</template>
      </el-table-column>
      <el-table-column label="问卷 ID" width="90" align="center">
        <template #default="{ row }">{{ row.questionnaireId == null ? '—' : row.questionnaireId }}</template>
      </el-table-column>
      <el-table-column prop="failCount" label="已失败次数" width="100" align="center">
        <template #default="{ row }">
          <span v-if="row.failCount == null">—</span>
          <el-tag v-else size="mini" :type="row.failCount >= 10 ? 'danger' : 'warning'">{{ row.failCount }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="!narrowScreen" label="首次失败时间" width="170">
        <template #default="{ row }">{{ fmtTime(row.firstFailAt) }}</template>
      </el-table-column>
      <el-table-column v-if="!narrowScreen" label="下次处理时间" width="170">
        <template #default="{ row }">{{ row.status === 'dead' ? '—' : fmtTime(row.nextRetryAt) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag size="mini" :type="statusTagType(row.status)">
            {{ statusText(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="说明" min-width="220">
        <template #default="{ row }">
          <span
            v-if="row.failureReason"
            class="failure-reason"
            :title="failureTitle(row, row.failureReason)"
          >{{ row.failureReason }}</span>
          <span
            v-else-if="row.errorMessage"
            class="failure-reason"
            :title="failureTitle(row, spoolErrorMessage(row.errorMessage))"
          >{{ spoolErrorMessage(row.errorMessage) }}</span>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" min-width="150" fixed="right">
        <template #default="{ row }">
          <el-button
            v-permission="'survey:spool:retry'"
            size="mini"
            type="text"
            :disabled="!!row.errorMessage"
            @click="redeliver(row)"
          >重新投递</el-button>
          <el-button
            v-permission="'survey:spool:dead'"
            v-if="row.status === 'spool'"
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
 * 后端链路：Producer 未获持久化确认 → Redis pending → processing(租约) →
 * MQ 确认后删除；失败退避重排，20 次后转死信。processing 租约到期会自动恢复。
 * 接口：src/api/answerSpool.js → GET/POST /api/exam/answer-spool。
 */
import PageHeader from '@/components/base/PageHeader.vue'
import QueryBar from '@/components/base/QueryBar.vue'
import ProTable from '@/components/base/ProTable.vue'
import EmptyState from '@/components/base/EmptyState.vue'
import { fetchSpoolList, redeliverSpool, moveSpoolToDead } from '@/api/answerSpool'
import { safeUserMessage } from '@shared/errorMessages.mjs'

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
    spoolErrorMessage (message) {
      return safeUserMessage(message, '暂存消息无法读取，请联系管理员')
    },

    failureTitle (row, reason) {
      return `${reason}\n记录 ID：${row.spoolId || '—'}`
    },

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
        const message = row.status === 'processing'
          ? `答卷者 ${row.userId} 正在处理中，强制重新投递可能产生重复消息，是否继续？`
          : `立即重新投递答卷者 ${row.userId} 的交卷消息？`
        await this.$confirm(message, '重新投递', { type: 'warning' })
      } catch (e) {
        return
      }
      try {
        await redeliverSpool(row.spoolId)
        this.$message.success('重新投递成功')
      } catch (e) {
        // 失败原因由 request.js 统一提示，不能再追加成功提示
      } finally {
        await this.load().catch(() => {})
      }
    },

    async moveToDead (row) {
      try {
        await this.$confirm(`将答卷者 ${row.userId} 的交卷消息转入死信？转死后不再自动补投。`, '转死信', { type: 'warning' })
      } catch (e) {
        return
      }
      try {
        await moveSpoolToDead(row.spoolId)
        this.$message.success('已转入死信')
      } catch (e) {
        // 失败原因由 request.js 统一提示，不能再追加成功提示
      } finally {
        await this.load().catch(() => {})
      }
    },

    statusText (status) {
      return { spool: '待补投', processing: '处理中', dead: '死信' }[status] || status
    },

    statusTagType (status) {
      if (status === 'dead') return 'danger'
      if (status === 'processing') return 'warning'
      return 'info'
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

<style scoped>
.failure-reason {
  display: inline-block;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: middle;
}
</style>

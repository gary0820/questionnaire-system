<template>
  <div>
    <query-bar :loading="loading" @search="search" @reset="reset">
      <el-form-item label="问卷">
        <el-select v-model="query.questionnaireId" size="small" placeholder="全部问卷" style="width: 180px" clearable filterable>
          <el-option v-for="item in questionnaires" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="showAreaFilter" label="地区">
        <area-cascader
          :city.sync="query.city"
          :county.sync="query.county"
          :options="areas"
          :disabled="!areas.length"
          :placeholder="areas.length ? '请选择市 / 区县' : '地区选项暂不可用'"
          style="width: 220px"
        />
      </el-form-item>
      <el-form-item label="姓名">
        <el-input v-model="query.realName" size="small" placeholder="模糊匹配" style="width: 140px" clearable />
      </el-form-item>
      <el-form-item v-if="!schoolScoped" label="学校">
        <el-input v-model="query.schoolName" size="small" placeholder="学校名称" style="width: 180px" clearable />
      </el-form-item>
    </query-bar>

    <div v-if="downloadTaskId" class="export-download-hint" role="status">
      <span>导出文件已生成，请在浏览器下载列表确认；如未完成，可重新下载。</span>
      <el-button v-permission="'survey:answer:unsubmitted:export'" type="text" size="small" :disabled="exporting" @click="retryExportDownload">重新下载</el-button>
      <el-button type="text" size="small" :disabled="exporting" @click="dismissExportDownload">关闭</el-button>
    </div>

    <pro-table
      :data="rows"
      :loading="loading"
      :total="total || 0"
      :show-pager="totalKnown"
      :page.sync="page"
      :page-size.sync="pageSize"
      :row-key="assignmentKey"
      @page-change="handlePageChange"
      @size-change="handlePageSizeChange"
    >
      <template #toolbar>
        <div class="unsubmitted__toolbar">
          <span class="unsubmitted__count">
            {{ totalText }}
            <el-button v-if="countFailed" type="text" size="mini" @click="loadTotal">重试</el-button>
          </span>
          <el-button
            v-permission="'survey:answer:unsubmitted:export'"
            size="small"
            icon="el-icon-download"
            :loading="exporting"
            :disabled="loading"
            @click="exportUnsubmitted"
          >{{ exportButtonText }}</el-button>
        </div>
      </template>

      <el-table-column label="账号" min-width="130">
        <template #default="{ row }">{{ display(row.account) }}</template>
      </el-table-column>
      <el-table-column label="问卷" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">{{ display(row.questionnaireName) }}</template>
      </el-table-column>
      <el-table-column label="姓名" width="100">
        <template #default="{ row }">{{ display(row.name) }}</template>
      </el-table-column>
      <el-table-column label="学校" min-width="200" show-overflow-tooltip>
        <template #default="{ row }">{{ display(row.schoolName) }}</template>
      </el-table-column>
      <el-table-column v-if="!narrowScreen" label="地区" width="150">
        <template #default="{ row }">{{ display(row.regionName) }}</template>
      </el-table-column>
    </pro-table>

    <div v-if="!totalKnown" class="unsubmitted__pager">
      <span>第 {{ page }} 页</span>
      <el-button size="mini" icon="el-icon-arrow-left" :disabled="loading || page <= 1" @click="previousPage">上一页</el-button>
      <el-button size="mini" :disabled="loading || !hasNext" @click="nextPage">下一页<i class="el-icon-arrow-right el-icon--right" /></el-button>
    </div>
  </div>
</template>

<script>
/**
 * 未答卷人员：不选问卷时展示全部“人员×问卷”未答组合。
 * 首屏先显示当前页，精确总数随后独立加载。
 */
import QueryBar from '@/components/base/QueryBar.vue'
import ProTable from '@/components/base/ProTable.vue'
import AreaCascader from '@/components/biz/AreaCascader.vue'
import {
  getUnsubmittedPage,
  getUnsubmittedCount,
  createUnsubmittedExportTask,
  getAnswerExportTask,
  answerExportDownloadUrl
} from '@/api/answer'
import { triggerUrlDownload } from '@/utils/download'
import { displayErrorMessage, safeUserMessage } from '@shared/errorMessages.mjs'
import {
  ANSWER_EXPORT_KIND_UNSUBMITTED,
  clearAnswerExportTask,
  isMissingAnswerExportTask,
  loadAnswerExportState,
  markAnswerExportReady,
  saveAnswerExportTask
} from '@/utils/answerExportTask'

export default {
  name: 'UnsubmittedPanel',

  components: { QueryBar, ProTable, AreaCascader },

  props: {
    questionnaires: { type: Array, default: () => [] },
    schoolScoped: { type: Boolean, default: false },
    areaScoped: { type: Boolean, default: false },
    areas: { type: Array, default: () => [] }
  },

  data () {
    return {
      loading: false,
      exporting: false,
      exportPercent: null,
      exportStatus: null,
      downloadTaskId: null,
      total: null,
      totalKnown: false,
      countLoading: false,
      countFailed: false,
      loadSequence: 0,
      pageSequence: 0,
      page: 1,
      pageSize: 10,
      hasNext: false,
      rows: [],
      query: { questionnaireId: null, city: '', county: '', realName: '', schoolName: '' },
      applied: null
    }
  },

  computed: {
    showAreaFilter () {
      return !this.areaScoped && !this.schoolScoped && this.areas.length > 0
    },

    totalText () {
      if (this.countLoading) return '正在统计未答卷总数…'
      if (this.countFailed) return '统计未答卷总数失败'
      if (!this.totalKnown) return '未统计总数'
      return `共 ${this.total} 条未答卷记录`
    },

    exportButtonText () {
      if (!this.exporting) return '导出未答卷人员'
      if (this.exportStatus === 'QUEUED') return '任务排队中'
      if (this.exportStatus === 'SUCCEEDED') return '正在下载'
      if (this.exportPercent === null) return '正在统计'
      return `生成中 ${this.exportPercent}%`
    }
  },

  methods: {
    display (value) {
      return value === null || value === undefined || value === '' ? '—' : value
    },

    assignmentKey (row) {
      return `${row.questionnaireId}:${row.userId}`
    },

    appliedParams () {
      const params = {}
      if (this.applied && this.applied.questionnaireIds.length) {
        params.questionnaireIds = this.applied.questionnaireIds
      }
      if (!this.areaScoped && !this.schoolScoped && this.applied.city) params.city = this.applied.city
      if (!this.areaScoped && !this.schoolScoped && this.applied.county) params.county = this.applied.county
      if (this.applied.realName) params.realName = this.applied.realName
      if (!this.schoolScoped && this.applied.schoolName) params.schoolName = this.applied.schoolName
      return params
    },

    applyTotal (total) {
      this.total = total
      this.totalKnown = true
      const lastPage = Math.max(1, Math.ceil(total / this.pageSize))
      if (this.page > lastPage) {
        this.page = lastPage
        this.loadPage()
      }
    },

    async loadPage () {
      const sequence = ++this.pageSequence
      this.loading = true
      // 与名单管理保持一致：翻页期间保留当前页数据，只显示 loading 遮罩。
      // 提前清空 rows 会让表格和分页栏上下跳动。
      try {
        const params = { ...this.appliedParams(), page: this.page, size: this.pageSize }
        const result = await getUnsubmittedPage(params)
        if (sequence !== this.pageSequence) return
        this.rows = Array.isArray(result && result.rows) ? result.rows : []
        this.hasNext = Boolean(result && result.hasNext)
        if (result && result.totalKnown && result.total !== null && result.total !== undefined) {
          this.applyTotal(Number(result.total))
        }
      } catch (error) {
        if (sequence !== this.pageSequence) return
        this.rows = []
        this.hasNext = false
        this.$message.error(displayErrorMessage(error, '查询未答卷人员失败，请稍后重试'))
      } finally {
        if (sequence === this.pageSequence) this.loading = false
      }
    },

    async loadTotal () {
      const sequence = ++this.loadSequence
      this.countLoading = true
      this.countFailed = false
      try {
        const result = await getUnsubmittedCount(this.appliedParams())
        if (sequence !== this.loadSequence) return
        const total = result && result.total !== null && result.total !== undefined
          ? Number(result.total) : NaN
        if (!Number.isSafeInteger(total) || total < 0) throw new Error('未答卷总数无效')
        this.applyTotal(total)
      } catch (error) {
        if (sequence === this.loadSequence) {
          this.countFailed = true
          this.$message.error(displayErrorMessage(error, '统计未答卷总数失败，请稍后重试'))
        }
      } finally {
        if (sequence === this.loadSequence) this.countLoading = false
      }
    },

    async refresh () {
      // 立即作废旧统计，避免筛选切换后旧结果覆盖新条件。
      const sequence = ++this.loadSequence
      this.countLoading = true
      this.countFailed = false
      await this.loadPage()
      if (sequence !== this.loadSequence) return
      if (this.totalKnown) {
        this.countLoading = false
      } else {
        this.loadTotal()
      }
    },

    async exportUnsubmitted () {
      this.exporting = true
      this.exportPercent = null
      this.exportStatus = 'QUEUED'
      try {
        const task = await createUnsubmittedExportTask(this.appliedParams())
        this.downloadTaskId = null
        saveAnswerExportTask(
          ANSWER_EXPORT_KIND_UNSUBMITTED,
          this.exportTaskOwnerId(),
          task.taskId
        )
        await this.waitForExport(task.taskId)
      } catch (error) {
        if (isMissingAnswerExportTask(error)) {
          clearAnswerExportTask(
            ANSWER_EXPORT_KIND_UNSUBMITTED,
            this.exportTaskOwnerId()
          )
        }
        this.$message.error(displayErrorMessage(error, '导出未答卷人员失败，请稍后重试'))
      } finally {
        this.exporting = false
        this.exportPercent = null
        this.exportStatus = null
      }
    },

    async waitForExport (taskId) {
      this._exportPolling = true
      while (this._exportPolling) {
        const task = await getAnswerExportTask(taskId)
        this.exportStatus = task.status
        if (task.progressPercent !== null && task.progressPercent !== undefined) {
          this.exportPercent = task.progressPercent
        }
        if (task.status === 'SUCCEEDED') {
          this.downloadTaskId = taskId
          markAnswerExportReady(ANSWER_EXPORT_KIND_UNSUBMITTED, this.exportTaskOwnerId(), taskId)
          this._downloadAttempt = (this._downloadAttempt || 0) + 1
          const attempt = this._downloadAttempt
          await triggerUrlDownload(answerExportDownloadUrl(task.downloadToken), () => {
            if (this.downloadTaskId === taskId && this._downloadAttempt === attempt && !this._isDestroyed) {
              this.$message.error('下载失败，请重新导出或稍后重试')
            }
          }, task.fileName)
          return
        }
        if (task.status === 'FAILED') {
          this.downloadTaskId = null
          clearAnswerExportTask(
            ANSWER_EXPORT_KIND_UNSUBMITTED,
            this.exportTaskOwnerId()
          )
          throw new Error(safeUserMessage(task.errorMessage, '导出生成失败，请稍后重试'))
        }
        if (task.status === 'EXPIRED') {
          this.downloadTaskId = null
          clearAnswerExportTask(
            ANSWER_EXPORT_KIND_UNSUBMITTED,
            this.exportTaskOwnerId()
          )
          throw new Error('导出任务已过期，请重新提交')
        }
        await new Promise(resolve => window.setTimeout(resolve, 2000))
      }
    },

    exportTaskOwnerId () {
      const user = this.$store && this.$store.state ? this.$store.state.user : null
      return user ? user.userId : null
    },

    async retryExportDownload () {
      if (!this.downloadTaskId || this.exporting) return
      this.exporting = true
      try {
        await this.waitForExport(this.downloadTaskId)
      } catch (error) {
        if (isMissingAnswerExportTask(error)) {
          clearAnswerExportTask(ANSWER_EXPORT_KIND_UNSUBMITTED, this.exportTaskOwnerId())
          this.downloadTaskId = null
        }
        this.$message.error(displayErrorMessage(error, '下载失败，请稍后重试'))
      } finally {
        this.exporting = false
        this.exportPercent = null
        this.exportStatus = null
      }
    },

    dismissExportDownload () {
      clearAnswerExportTask(ANSWER_EXPORT_KIND_UNSUBMITTED, this.exportTaskOwnerId())
      this.downloadTaskId = null
    },

    async restoreExportTask () {
      const ownerId = this.exportTaskOwnerId()
      const saved = loadAnswerExportState(ANSWER_EXPORT_KIND_UNSUBMITTED, ownerId)
      if (!saved) return
      if (saved.ready) {
        this.downloadTaskId = saved.taskId
        return
      }

      this.exporting = true
      this.exportPercent = null
      this.exportStatus = 'QUEUED'
      try {
        await this.waitForExport(saved.taskId)
      } catch (error) {
        if (isMissingAnswerExportTask(error)) {
          clearAnswerExportTask(ANSWER_EXPORT_KIND_UNSUBMITTED, ownerId)
          this.$message.warning('上次导出任务已失效，请重新提交')
        } else {
          this.$message.error(displayErrorMessage(error, '恢复导出进度失败，请稍后重试'))
        }
      } finally {
        this.exporting = false
        this.exportPercent = null
        this.exportStatus = null
      }
    },

    handlePageChange (page) {
      this.page = page
      this.loadPage()
    },

    handlePageSizeChange (pageSize) {
      this.page = 1
      this.pageSize = pageSize
      this.loadPage()
    },

    previousPage () {
      if (this.page <= 1) return
      this.page -= 1
      this.loadPage()
    },

    nextPage () {
      if (!this.hasNext) return
      this.page += 1
      this.loadPage()
    },

    search () {
      this.page = 1
      this.total = null
      this.totalKnown = false
      this.applied = {
        questionnaireIds: this.query.questionnaireId ? [this.query.questionnaireId] : [],
        city: this.areaScoped || this.schoolScoped ? '' : this.query.city,
        county: this.areaScoped || this.schoolScoped ? '' : this.query.county,
        realName: this.query.realName.trim(),
        schoolName: this.schoolScoped ? '' : this.query.schoolName.trim()
      }
      this.refresh()
    },

    reset () {
      this.query = { questionnaireId: null, city: '', county: '', realName: '', schoolName: '' }
      this.applied = { questionnaireIds: [], city: '', county: '', realName: '', schoolName: '' }
      this.page = 1
      this.total = null
      this.totalKnown = false
      this.hasNext = false
      this.rows = []
      this.refresh()
    }
  },

  created () {
    this.applied = { questionnaireIds: [], city: '', county: '', realName: '', schoolName: '' }
    this.refresh()
    this.restoreExportTask()
  },

  beforeDestroy () {
    this._exportPolling = false
    this.loadSequence += 1
    this.pageSequence += 1
  }
}
</script>

<style scoped>
.export-download-hint {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 0 0 12px;
  color: #606266;
  font-size: 13px;
}

.unsubmitted__count {
  font-size: 12px;
  color: #909399;
}

.unsubmitted__toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.unsubmitted__pager {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  padding: 12px 16px;
  color: #909399;
  font-size: 12px;
}
</style>

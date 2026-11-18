<template>
  <div class="query-page">
    <page-header title="答卷管理" />

    <el-tabs v-model="activeTab">
      <el-tab-pane label="已交答卷" name="submitted">
    <query-bar :loading="loading" :collapsible="true" @search="search" @reset="reset">
      <el-form-item label="问卷">
        <el-select v-model="query.questionnaireId" size="small" placeholder="全部问卷" style="width: 180px" clearable filterable>
          <el-option v-for="item in questionnaires" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="姓名">
        <el-input v-model="query.realName" size="small" placeholder="模糊匹配" style="width: 140px" clearable />
      </el-form-item>
      <el-form-item v-if="!schoolScoped" label="学校">
        <el-input v-model="query.schoolName" size="small" placeholder="学校名称" style="width: 180px" clearable />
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
    </query-bar>

    <div v-if="downloadTaskId" class="export-download-hint" role="status">
      <span>导出文件已生成，请在浏览器下载列表确认；如未完成，可重新下载。</span>
      <el-button v-permission="'survey:answer:export'" type="text" size="small" :disabled="exporting" @click="retryExportDownload">重新下载</el-button>
      <el-button type="text" size="small" :disabled="exporting" @click="dismissExportDownload">关闭</el-button>
    </div>

    <pro-table
      :data="pageRows"
      :loading="loading"
      :total="total"
      :page.sync="page"
      :page-size.sync="pageSize"
      row-key="id"
      @page-change="handlePageChange"
      @size-change="handlePageSizeChange"
    >
      <template #toolbar>
        <div class="query-page__toolbar">
          <span class="query-page__count">共 {{ total }} 条记录</span>
          <span>
            <el-button
              v-permission="'survey:answer:export'"
              size="small"
              icon="el-icon-download"
              :loading="exporting"
              :disabled="loading || exporting"
              @click="openExportDialog"
            >{{ exportButtonText }}</el-button>
          </span>
        </div>
      </template>

      <el-table-column label="账号" min-width="130">
        <template #default="{ row }">{{ display(row.account) }}</template>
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
      <el-table-column label="问卷" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">{{ questionnaireName(row) }}</template>
      </el-table-column>
      <el-table-column v-if="!narrowScreen" label="提交时间" width="165">
        <template #default="{ row }">{{ display(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="100" align="center">
        <template #default="{ row }">
          <el-button v-permission="'survey:answer:detail'" type="text" size="mini" @click="openDetail(row)">查看答卷</el-button>
        </template>
      </el-table-column>
    </pro-table>
      </el-tab-pane>
      <el-tab-pane v-if="canViewUnsubmitted" label="未答卷人数" name="unsubmitted" lazy>
        <unsubmitted-panel :questionnaires="questionnaires" :school-scoped="schoolScoped"
          :area-scoped="areaScoped" :areas="areas" />
      </el-tab-pane>
    </el-tabs>

    <el-dialog title="导出已答卷" :visible.sync="exportDialogOpen" width="460px"
      :close-on-click-modal="!exporting" :close-on-press-escape="!exporting" append-to-body>
      <el-checkbox v-model="includeDuplicateRecords">包含重复提交记录</el-checkbox>
      <p class="export-dialog__hint">
        {{ includeDuplicateRecords ? '将导出全部历史提交记录。' : '每人每卷仅导出最新一次提交。' }}
      </p>
      <template #footer>
        <el-button size="small" :disabled="exporting" @click="exportDialogOpen = false">取消</el-button>
        <el-button type="primary" size="small" :loading="exporting" @click="exportAnswers">开始导出</el-button>
      </template>
    </el-dialog>

    <!-- 答卷详情 -->
    <el-drawer
      :visible.sync="detailVisible"
      :title="detailTitle"
      size="720px"
      destroy-on-close
    >
      <div v-if="detailLoading" style="text-align: center; padding: 40px;">
        <i class="el-icon-loading" style="font-size: 32px;"></i>
      </div>
      <div v-else-if="detailData" style="padding: 0 20px 20px;">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="答卷者">{{ detailData.realName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="账号">{{ detailData.username || '—' }}</el-descriptions-item>
          <el-descriptions-item label="问卷" :span="2">{{ detailData.questionnaireName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="提交时间" :span="2">{{ fmtTime(detailData.createTime) }}</el-descriptions-item>
        </el-descriptions>

        <answer-sheet-viewer
          v-if="detailData.paper && detailData.paper.questions"
          class="answer-detail__sheet"
          :questions="detailData.paper.questions"
          :answers="detailData.answers"
        />
      </div>
    </el-drawer>
  </div>
</template>

<script>
/**
 * 答卷管理
 *
 * 与「名单管理」的区别：那边管的是"人"（exam_user），这边看的是"答卷"（answer）。
 * 列表默认每人每卷只展示最新一次提交；历史重复记录只在导出时按需包含。
 *
 * 列表只加载服务端分页数据；「查看答卷」再请求单条详情，
 * 使用共享 QuestionRenderer 按题型只读回显，避免原始 key/JSON 直接展示。
 */
import PageHeader from '@/components/base/PageHeader.vue'
import QueryBar from '@/components/base/QueryBar.vue'
import ProTable from '@/components/base/ProTable.vue'
import AreaCascader from '@/components/biz/AreaCascader.vue'
import AnswerSheetViewer from '@/components/biz/AnswerSheetViewer.vue'
import {
  getAnswerPage,
  getAnswerDetail,
  createAnswerExportTask,
  getAnswerExportTask,
  answerExportDownloadUrl
} from '@/api/answer'
import { getScopedQuestionnaires } from '@/api/report'
import { hasPermission, isSchoolAdmin } from '@/utils/permissions.mjs'
import { listScopedOrgs } from '@/api/org'
import { buildScopedAreaOptions, resolveScopedOrgLevel } from '@/utils/scopedAreas.mjs'
import { triggerUrlDownload } from '@/utils/download'
import { displayErrorMessage, safeUserMessage } from '@shared/errorMessages.mjs'
import {
  ANSWER_EXPORT_KIND_SUBMITTED,
  clearAnswerExportTask,
  isMissingAnswerExportTask,
  loadAnswerExportState,
  markAnswerExportReady,
  loadAnswerManageTab,
  saveAnswerExportTask,
  saveAnswerManageTab
} from '@/utils/answerExportTask'
import UnsubmittedPanel from './UnsubmittedPanel.vue'

export default {
  name: 'AnswerManageView',

  components: { PageHeader, QueryBar, ProTable, AreaCascader, AnswerSheetViewer, UnsubmittedPanel },

  data () {
    return {
      activeTab: loadAnswerManageTab(),
      loading: false,
      exporting: false,
      exportDialogOpen: false,
      includeDuplicateRecords: false,
      exportPercent: null,
      exportStatus: null,
      downloadTaskId: null,
      page: 1,
      pageSize: 10,
      total: 0,
      pageRows: [],
      appliedRealName: '',
      appliedSchoolName: '',
      appliedQuestionnaireId: null,
      appliedCity: '',
      appliedCounty: '',

      query: { questionnaireId: null, realName: '', schoolName: '', city: '', county: '' },

      questionnaires: [],

      orgs: [],
      scopeOrgType: '',
      areas: [],

      detailVisible: false,
      detailLoading: false,
      detailRow: null,
      detailData: null
    }
  },

  computed: {
    detailTitle () {
      if (!this.detailRow) return '答卷详情'
      return this.display(this.detailRow.name)
    },

    exportButtonText () {
      if (!this.exporting) return '导出已答卷'
      if (this.exportStatus === 'QUEUED') return '任务排队中'
      if (this.exportStatus === 'SUCCEEDED') return '正在下载'
      if (this.exportPercent === null) return '正在统计'
      return `生成中 ${this.exportPercent}%`
    },

    isSchoolAdmin () {
      return isSchoolAdmin(this.$store.state.user)
    },

    schoolScoped () {
      return this.scopeOrgType === 'school' || (!this.scopeOrgType && this.isSchoolAdmin)
    },

    areaScoped () {
      return this.scopeOrgType === 'county' || this.scopeOrgType === 'school'
    },

    showAreaFilter () {
      return this.areas.length > 0
    },

    canViewUnsubmitted () {
      return hasPermission(this.$store.state.user, 'survey:answer:unsubmitted')
    }
  },

  watch: {
    activeTab (tab) {
      saveAnswerManageTab(tab)
    }
  },

  methods: {
    display (value) {
      return value === null || value === undefined || value === '' ? '—' : value
    },

    questionnaireName (row) {
      // 行上带的是 exam 服务按 question 题库换来的名字，最准；
      // 问卷下拉列表只是当前辖区「有应填名单」的选项，可能不包含这条历史答卷的问卷。
      if (row.questionnaireName) return row.questionnaireName
      const item = this.questionnaires.find(q => q.id === row.questionnaireId)
      return item ? item.name : `问卷 #${row.questionnaireId}`
    },

    async loadQuestionnaires () {
      try {
        const result = await getScopedQuestionnaires()
        this.questionnaires = Array.isArray(result) ? result : []
      } catch (error) {
        console.error('加载问卷列表失败', error)
        this.questionnaires = []
      }
    },

    async loadScopedAreas () {
      try {
        const orgs = await listScopedOrgs()
        this.orgs = Array.isArray(orgs) ? orgs : []
        this.scopeOrgType = resolveScopedOrgLevel(this.orgs)
        this.areas = buildScopedAreaOptions(this.orgs)
      } catch (error) {
        console.error('加载授权机构范围失败', error)
        this.orgs = []
        this.scopeOrgType = this.isSchoolAdmin ? 'school' : ''
        this.areas = []
      }
    },

    filterParams () {
      const params = {}
      if (this.appliedRealName) params.realName = this.appliedRealName
      if (!this.schoolScoped && this.appliedSchoolName) params.schoolName = this.appliedSchoolName
      if (this.appliedQuestionnaireId !== null) params.questionnaireId = this.appliedQuestionnaireId
      if (!this.areaScoped && this.appliedCity) params.city = this.appliedCity
      if (!this.areaScoped && this.appliedCounty) params.county = this.appliedCounty
      return params
    },

    async loadPage (reuseTotal = false) {
      this.loading = true
      // 与名单管理保持一致：翻页时保留上一页数据并用 loading 遮罩，
      // 不清空 table data，避免表格高度塌陷导致分页按钮上下跳动。
      try {
        const params = { ...this.filterParams(), page: this.page, size: this.pageSize }
        if (reuseTotal && this.total > 0) params.knownTotal = this.total
        const result = await getAnswerPage(params)
        this.pageRows = Array.isArray(result && result.rows) ? result.rows : []
        this.total = Number(result && result.total) || 0
      } catch (error) {
        this.pageRows = []
        this.total = 0
        // request 拦截器已展示后端错误（包括姓名命中人数超限）。
      } finally {
        this.loading = false
      }
    },

    handlePageChange (page) {
      this.page = page
      this.loadPage(true)
    },

    handlePageSizeChange (pageSize) {
      this.page = 1
      this.pageSize = pageSize
      this.loadPage(true)
    },

    search () {
      this.page = 1
      this.appliedRealName = this.query.realName.trim()
      this.appliedSchoolName = this.schoolScoped ? '' : this.query.schoolName.trim()
      this.appliedQuestionnaireId = this.query.questionnaireId || null
      this.appliedCity = this.areaScoped ? '' : this.query.city
      this.appliedCounty = this.areaScoped ? '' : this.query.county
      this.loadPage()
    },

    reset () {
      this.query = { questionnaireId: null, realName: '', schoolName: '', city: '', county: '' }
      this.page = 1
      this.appliedRealName = ''
      this.appliedSchoolName = ''
      this.appliedQuestionnaireId = null
      this.appliedCity = ''
      this.appliedCounty = ''
      this.loadPage()
    },

    async openDetail (row) {
      this.detailRow = row
      this.detailVisible = true
      this.detailLoading = true
      this.detailData = null
      try {
        this.detailData = await getAnswerDetail(row.id)
      } catch (error) {
        this.$message.error('加载答卷详情失败')
      } finally {
        this.detailLoading = false
      }
    },

    openExportDialog () {
      if (!this.questionnaires.length) {
        this.$message.warning('暂无可导出的问卷')
        return
      }
      this.exportDialogOpen = true
    },

    async exportAnswers () {
      this.exportDialogOpen = false
      this.exporting = true
      this.exportPercent = null
      this.exportStatus = 'QUEUED'
      try {
        const task = await createAnswerExportTask({
          ...this.filterParams(),
          includeDuplicateRecords: this.includeDuplicateRecords
        })
        this.downloadTaskId = null
        saveAnswerExportTask(
          ANSWER_EXPORT_KIND_SUBMITTED,
          this.exportTaskOwnerId(),
          task.taskId
        )
        await this.waitForExport(task.taskId)
      } catch (error) {
        if (isMissingAnswerExportTask(error)) {
          clearAnswerExportTask(
            ANSWER_EXPORT_KIND_SUBMITTED,
            this.exportTaskOwnerId()
          )
        }
        this.$message.error(displayErrorMessage(error, '导出已答卷失败，请稍后重试'))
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
          markAnswerExportReady(ANSWER_EXPORT_KIND_SUBMITTED, this.exportTaskOwnerId(), taskId)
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
            ANSWER_EXPORT_KIND_SUBMITTED,
            this.exportTaskOwnerId()
          )
          throw new Error(safeUserMessage(task.errorMessage, '导出生成失败，请稍后重试'))
        }
        if (task.status === 'EXPIRED') {
          this.downloadTaskId = null
          clearAnswerExportTask(
            ANSWER_EXPORT_KIND_SUBMITTED,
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
          clearAnswerExportTask(ANSWER_EXPORT_KIND_SUBMITTED, this.exportTaskOwnerId())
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
      clearAnswerExportTask(ANSWER_EXPORT_KIND_SUBMITTED, this.exportTaskOwnerId())
      this.downloadTaskId = null
    },

    async restoreExportTask () {
      const ownerId = this.exportTaskOwnerId()
      const saved = loadAnswerExportState(ANSWER_EXPORT_KIND_SUBMITTED, ownerId)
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
          clearAnswerExportTask(ANSWER_EXPORT_KIND_SUBMITTED, ownerId)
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

    fmtTime (ts) {
      if (!ts) return '—'
      return new Date(ts).toLocaleString('zh-CN', {
        year: 'numeric',
        month: '2-digit',
        day: '2-digit',
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
        hour12: false
      }).replace(/\//g, '-')
    }
  },

  mounted () {
    if (!this.canViewUnsubmitted) this.activeTab = 'submitted'
    this.loadQuestionnaires()
    this.loadScopedAreas()
    this.loadPage()
    this.restoreExportTask()
  },

  beforeDestroy () {
    this._exportPolling = false
  }
}

</script>

<style scoped>
.query-page__count {
  font-size: 12px;
  color: #909399;
}

.query-page__toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.export-download-hint {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 0 0 12px;
  color: #606266;
  font-size: 13px;
}

.export-dialog__hint {
  margin: 10px 0 0;
  color: #909399;
  font-size: 12px;
}

.query-page ::v-deep .el-dialog {
  max-width: calc(100vw - 32px);
}

.answer-detail__sheet {
  margin-top: 20px;
}

</style>

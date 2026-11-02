<template>
  <div>
    <query-bar :loading="loading" @search="search" @reset="reset">
      <el-form-item label="问卷">
        <el-select v-model="query.questionnaireId" size="small" placeholder="全部问卷" style="width: 180px" clearable filterable>
          <el-option v-for="item in questionnaires" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="地区">
        <area-cascader
          :city.sync="query.city"
          :county.sync="query.county"
          :options="areas"
          style="width: 220px"
        />
      </el-form-item>
      <el-form-item label="姓名">
        <el-input v-model="query.realName" size="small" placeholder="模糊匹配" style="width: 140px" clearable />
      </el-form-item>
      <el-form-item label="学校">
        <el-input v-model="query.schoolName" size="small" placeholder="学校名称" style="width: 180px" clearable />
      </el-form-item>
    </query-bar>

    <pro-table
      :data="rows"
      :loading="loading"
      :total="total"
      :page.sync="page"
      :page-size.sync="pageSize"
      :row-key="assignmentKey"
      @page-change="handlePageChange"
      @size-change="handlePageSizeChange"
    >
      <template #toolbar>
        <div class="unsubmitted__toolbar">
          <span class="unsubmitted__count">{{ searched ? `共 ${total} 条未答卷记录` : '正在加载全部未答卷记录' }}</span>
          <el-button
            size="small"
            icon="el-icon-download"
            :loading="exporting"
            :disabled="!applied || loading"
            @click="exportUnsubmitted"
          >导出未答卷人员</el-button>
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
      <el-table-column label="地区" width="150">
        <template #default="{ row }">{{ display(row.regionName) }}</template>
      </el-table-column>
    </pro-table>
  </div>
</template>

<script>
/**
 * 未答卷人员：每个“用户 × 问卷”的应签记录减去已交记录。
 * 默认加载全部问卷；筛选只影响查询后的列表和导出。
 */
import QueryBar from '@/components/base/QueryBar.vue'
import ProTable from '@/components/base/ProTable.vue'
import AreaCascader from '@/components/biz/AreaCascader.vue'
import { getUnsubmittedPage, exportUnsubmittedExcel } from '@/api/answer'
import { AREA_OPTIONS } from '@/utils/areas'
import { fileTimestamp, saveBlob } from '@/utils/download'

export default {
  name: 'UnsubmittedPanel',

  components: { QueryBar, ProTable, AreaCascader },

  props: {
    questionnaires: { type: Array, default: () => [] }
  },

  data () {
    return {
      loading: false,
      exporting: false,
      searched: false,
      initialized: false,
      page: 1,
      pageSize: 10,
      total: 0,
      rows: [],
      query: { questionnaireId: null, city: '', county: '', realName: '', schoolName: '' },
      applied: null,
      areas: AREA_OPTIONS
    }
  },

  methods: {
    display (value) {
      return value === null || value === undefined || value === '' ? '—' : value
    },

    assignmentKey (row) {
      return `${row.questionnaireId}:${row.userId}`
    },

    allQuestionnaireIds () {
      return this.questionnaires.map(item => item.id)
    },

    defaultApplied () {
      return {
        questionnaireIds: this.allQuestionnaireIds(),
        city: '',
        county: '',
        realName: '',
        schoolName: ''
      }
    },

    appliedParams () {
      const params = {
        questionnaireIds: this.applied.questionnaireIds
      }
      if (this.applied.city) params.city = this.applied.city
      if (this.applied.county) params.county = this.applied.county
      if (this.applied.realName) params.realName = this.applied.realName
      if (this.applied.schoolName) params.schoolName = this.applied.schoolName
      return params
    },

    async loadPage () {
      if (!this.applied || !this.applied.questionnaireIds.length) return
      this.loading = true
      this.rows = []
      try {
        const params = { ...this.appliedParams(), page: this.page, size: this.pageSize }
        const result = await getUnsubmittedPage(params)
        this.rows = Array.isArray(result && result.rows) ? result.rows : []
        this.total = Number(result && result.total) || 0
      } catch (error) {
        this.rows = []
        this.total = 0
      } finally {
        this.loading = false
        this.searched = true
      }
    },

    async exportUnsubmitted () {
      if (!this.applied) return
      this.exporting = true
      try {
        const blob = await exportUnsubmittedExcel(this.appliedParams())
        const stamp = fileTimestamp()
        const ids = this.applied.questionnaireIds
        const questionnaire = ids.length === 1
          ? this.questionnaires.find(item => item.id === ids[0])
          : null
        const name = questionnaire ? questionnaire.name : '全部问卷'
        await saveBlob(blob, `未答卷人员_${name}_${stamp}.xlsx`)
      } catch (error) {
        this.$message.error(error.message || '导出未答卷人员失败')
      } finally {
        this.exporting = false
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

    search () {
      if (!this.questionnaires.length) {
        this.$message.warning('问卷列表尚未加载')
        return
      }
      this.page = 1
      this.applied = {
        questionnaireIds: this.query.questionnaireId
          ? [this.query.questionnaireId]
          : this.allQuestionnaireIds(),
        city: this.query.city,
        county: this.query.county,
        realName: this.query.realName.trim(),
        schoolName: this.query.schoolName.trim()
      }
      this.loadPage()
    },

    reset () {
      this.query = { questionnaireId: null, city: '', county: '', realName: '', schoolName: '' }
      this.applied = this.defaultApplied()
      this.page = 1
      this.total = 0
      this.rows = []
      this.searched = false
      this.loadPage()
    }
  },

  watch: {
    questionnaires: {
      immediate: true,
      handler (value) {
        if (value.length && !this.initialized) {
          this.initialized = true
          this.reset()
        }
      }
    }
  }
}
</script>

<style scoped>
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
</style>

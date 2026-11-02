<template>
  <div>
    <query-bar :loading="loading" @search="search" @reset="reset">
      <el-form-item label="问卷" required>
        <el-select v-model="query.questionnaireId" size="small" placeholder="请选择问卷" style="width: 180px" filterable>
          <el-option v-for="item in questionnaires" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="地区" required>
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
    </query-bar>

    <pro-table
      :data="rows"
      :loading="loading"
      :total="total"
      :page.sync="page"
      :page-size.sync="pageSize"
      row-key="userId"
      @page-change="handlePageChange"
      @size-change="handlePageSizeChange"
    >
      <template #toolbar>
        <div class="unsubmitted__toolbar">
          <span class="unsubmitted__count">{{ searched ? `共 ${total} 人未答卷` : '请选择问卷和地区后查询' }}</span>
          <el-button
            size="small"
            icon="el-icon-download"
            :loading="exporting"
            :disabled="!searched || loading"
            @click="exportUnsubmitted"
          >导出未答卷人员</el-button>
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
      <el-table-column label="地区" width="150">
        <template #default="{ row }">{{ display(row.regionName) }}</template>
      </el-table-column>
    </pro-table>
  </div>
</template>

<script>
/**
 * 未答卷人员：某套问卷的应答名单（启用中、角色映射到该卷）减去已交过该卷的人。
 * 问卷和市必选：一套卷的应答名单可达数万人，不限定地区时差集太大。
 */
import QueryBar from '@/components/base/QueryBar.vue'
import ProTable from '@/components/base/ProTable.vue'
import AreaCascader from '@/components/biz/AreaCascader.vue'
import { getUnsubmittedPage, exportUnsubmittedCsv } from '@/api/answer'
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
      page: 1,
      pageSize: 10,
      total: 0,
      rows: [],
      query: { questionnaireId: null, city: '', county: '', realName: '' },
      applied: null,
      areas: AREA_OPTIONS
    }
  },

  methods: {
    display (value) {
      return value === null || value === undefined || value === '' ? '—' : value
    },

    async loadPage () {
      this.loading = true
      this.rows = []
      try {
        const params = { page: this.page, size: this.pageSize, questionnaireId: this.applied.questionnaireId, city: this.applied.city }
        if (this.applied.county) params.county = this.applied.county
        if (this.applied.realName) params.realName = this.applied.realName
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
        const params = { questionnaireId: this.applied.questionnaireId, city: this.applied.city }
        if (this.applied.county) params.county = this.applied.county
        if (this.applied.realName) params.realName = this.applied.realName
        const blob = await exportUnsubmittedCsv(params)
        const stamp = fileTimestamp()
        const questionnaire = this.questionnaires.find(item => item.id === params.questionnaireId)
        const name = questionnaire ? questionnaire.name : `问卷${params.questionnaireId}`
        await saveBlob(blob, `未答卷人员_${name}_${stamp}.csv`)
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
      if (!this.query.questionnaireId) {
        this.$message.warning('请选择问卷')
        return
      }
      if (!this.query.city) {
        this.$message.warning('请选择地区（至少到市）')
        return
      }
      this.page = 1
      this.applied = { ...this.query, realName: this.query.realName.trim() }
      this.loadPage()
    },

    reset () {
      this.query = { questionnaireId: null, city: '', county: '', realName: '' }
      this.applied = null
      this.page = 1
      this.total = 0
      this.rows = []
      this.searched = false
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

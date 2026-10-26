<template>
  <div class="query-page">
    <page-header
      title="答卷管理"
      desc="answer 表：一行 = 一次提交。按问卷 ID、地区或姓名筛选提交记录。"
    />

    <query-bar :loading="loading" :collapsible="true" @search="search" @reset="reset">
      <el-form-item label="问卷 ID">
        <el-input v-model="query.questionnaireId" size="small" placeholder="输入问卷 ID" style="width: 180px" clearable />
      </el-form-item>
      <el-form-item label="姓名">
        <el-input v-model="query.realName" size="small" placeholder="模糊匹配" style="width: 140px" clearable />
      </el-form-item>
      <el-form-item label="地区">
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
        <span class="query-page__count">共 {{ total }} 条记录</span>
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
      <el-table-column label="问卷" width="160" show-overflow-tooltip>
        <template #default="{ row }">{{ display(row.questionnaireName) }}</template>
      </el-table-column>
      <el-table-column label="提交时间" width="165">
        <template #default="{ row }">{{ display(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="100" align="center">
        <template #default="{ row }">
          <el-button type="text" size="mini" @click="openDetail(row)">查看答卷</el-button>
        </template>
      </el-table-column>
    </pro-table>

    <!-- 答卷详情：整卷答案的明细接口待接入，先占位 -->
    <el-drawer
      :visible.sync="detailVisible"
      :title="detailTitle"
      size="720px"
      destroy-on-close
    >
      <el-empty description="答卷明细接口待接入，暂无法展示作答内容" />
    </el-drawer>
  </div>
</template>

<script>
/**
 * 答卷管理
 *
 * 与「名单管理」的区别：那边管的是"人"（exam_user），这边看的是"答卷"（answer）。
 * 表格的一行 = answer 表一次提交，同一个人多次提交会出现多行，
 * 提交先后以 answer.id 大小判断（id 大 = 提交晚）。
 *
 * 当前仅加载服务端分页数据；「查看答卷」入口已恢复，
 * 但分页接口不返回整卷答案，明细内容待后端接口接入后展示。
 */
import PageHeader from '@/components/base/PageHeader.vue'
import QueryBar from '@/components/base/QueryBar.vue'
import ProTable from '@/components/base/ProTable.vue'
import AreaCascader from '@/components/biz/AreaCascader.vue'
import { getAnswerPage } from '@/api/answer'

export default {
  name: 'AnswerManageView',

  components: { PageHeader, QueryBar, ProTable, AreaCascader },

  data () {
    return {
      loading: false,
      page: 1,
      pageSize: 10,
      total: 0,
      pageRows: [],
      appliedRealName: '',
      appliedQuestionnaireId: null,
      appliedCity: '',
      appliedCounty: '',

      query: { questionnaireId: '', realName: '', city: '', county: '' },

      areas: [],

      detailVisible: false,
      detailRow: null
    }
  },

  computed: {
    detailTitle () {
      if (!this.detailRow) return '答卷详情'
      return this.display(this.detailRow.name) + ' · ' + this.display(this.detailRow.questionnaireName)
    }
  },

  methods: {
    display (value) {
      return value === null || value === undefined || value === '' ? '—' : value
    },

    async loadPage () {
      this.loading = true
      this.pageRows = []
      try {
        const params = { page: this.page, size: this.pageSize }
        if (this.appliedRealName) params.realName = this.appliedRealName
        if (this.appliedQuestionnaireId !== null) params.questionnaireId = this.appliedQuestionnaireId
        if (this.appliedCity) params.city = this.appliedCity
        if (this.appliedCounty) params.county = this.appliedCounty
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
      this.loadPage()
    },

    handlePageSizeChange (pageSize) {
      this.page = 1
      this.pageSize = pageSize
      this.loadPage()
    },

    search () {
      const questionnaireId = this.query.questionnaireId.trim()
      if (questionnaireId && (!/^\d+$/.test(questionnaireId) || Number(questionnaireId) < 1 || Number(questionnaireId) > 2147483647)) {
        this.$message.error('请输入有效的问卷 ID')
        return
      }
      this.page = 1
      this.appliedRealName = this.query.realName.trim()
      this.appliedQuestionnaireId = questionnaireId ? Number(questionnaireId) : null
      this.appliedCity = this.query.city
      this.appliedCounty = this.query.county
      this.loadPage()
    },

    reset () {
      this.query = { questionnaireId: '', realName: '', city: '', county: '' }
      this.page = 1
      this.appliedRealName = ''
      this.appliedQuestionnaireId = null
      this.appliedCity = ''
      this.appliedCounty = ''
      this.loadPage()
    },

    openDetail (row) {
      this.detailRow = row
      this.detailVisible = true
    }
  },

  mounted () {
    this.loadPage()
  }
}
</script>

<style scoped>
.query-page__count {
  font-size: 12px;
  color: #909399;
}

</style>

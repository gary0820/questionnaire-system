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
      <el-table-column label="问卷" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">{{ questionnaireName(row.questionnaireId) }}</template>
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
      </el-tab-pane>
      <el-tab-pane label="未答卷人员" name="unsubmitted" lazy>
        <unsubmitted-panel :questionnaires="questionnaires" />
      </el-tab-pane>
    </el-tabs>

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
import { AREA_OPTIONS } from '@/utils/areas'
import UnsubmittedPanel from './UnsubmittedPanel.vue'

export default {
  name: 'AnswerManageView',

  components: { PageHeader, QueryBar, ProTable, AreaCascader, UnsubmittedPanel },

  data () {
    return {
      activeTab: 'submitted',
      loading: false,
      page: 1,
      pageSize: 10,
      total: 0,
      pageRows: [],
      appliedRealName: '',
      appliedQuestionnaireId: null,
      appliedCity: '',
      appliedCounty: '',

      query: { questionnaireId: null, realName: '', city: '', county: '' },

      // TODO 接 question 的 POST /inner/questionnaire/names（经 exam 补到出参里）——
      //      这 14 条与 sql/ 里 questionnaire 初始数据一致；后台不过滤草稿，历史答卷也要能对上名字
      questionnaires: [
        { id: 1, name: '小学学生问卷' },
        { id: 2, name: '小学体育与心理问卷' },
        { id: 3, name: '初中学生问卷' },
        { id: 4, name: '初中体育与心理问卷' },
        { id: 5, name: '小学数学教师问卷' },
        { id: 6, name: '小学科学教师问卷' },
        { id: 7, name: '小学体育教师问卷' },
        { id: 8, name: '小学心理教师问卷' },
        { id: 9, name: '初中数学教师问卷' },
        { id: 10, name: '初中物理教师问卷' },
        { id: 11, name: '小学校长问卷' },
        { id: 12, name: '初中校长问卷' },
        { id: 13, name: '优质均衡（教学点）' },
        { id: 14, name: '【草稿】测试问卷' }
      ],

      areas: AREA_OPTIONS,

      detailVisible: false,
      detailRow: null
    }
  },

  computed: {
    detailTitle () {
      if (!this.detailRow) return '答卷详情'
      return this.display(this.detailRow.name)
    }
  },

  methods: {
    display (value) {
      return value === null || value === undefined || value === '' ? '—' : value
    },

    questionnaireName (id) {
      const item = this.questionnaires.find(q => q.id === id)
      return item ? item.name : `问卷 #${id}`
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
      this.page = 1
      this.appliedRealName = this.query.realName.trim()
      this.appliedQuestionnaireId = this.query.questionnaireId || null
      this.appliedCity = this.query.city
      this.appliedCounty = this.query.county
      this.loadPage()
    },

    reset () {
      this.query = { questionnaireId: null, realName: '', city: '', county: '' }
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

<template>
  <div class="query-page">
    <page-header
      title="答卷管理"
      desc="answer 表：一行 = 一次提交。按问卷 / 地区 / 姓名筛选，点开看完整作答。"
    />

    <query-bar :loading="loading" :collapsible="true" @search="search" @reset="reset">
      <el-form-item label="问卷">
        <el-select v-model="query.questionnaireId" size="small" placeholder="全部" style="width: 180px" clearable>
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
          style="width: 220px"
        />
      </el-form-item>
    </query-bar>

    <pro-table
      :data="pageRows"
      :loading="loading"
      :total="filteredRows.length"
      :page.sync="page"
      :page-size.sync="pageSize"
      row-key="id"
    >
      <template #toolbar>
        <span class="query-page__count">共 {{ filteredRows.length }} 条记录</span>
        <el-button size="mini" icon="el-icon-download" @click="exportCsv">导出</el-button>
      </template>

      <el-table-column prop="username" label="账号" min-width="130" />
      <el-table-column prop="realName" label="姓名" width="100" />
      <el-table-column prop="schoolName" label="学校" min-width="200" show-overflow-tooltip />
      <el-table-column label="地区" width="150">
        <template #default="{ row }">{{ row.city }}{{ row.county ? ' / ' + row.county : '' }}</template>
      </el-table-column>
      <el-table-column label="问卷" width="160" show-overflow-tooltip>
        <template #default="{ row }">{{ qnName(row.questionnaireId) }}</template>
      </el-table-column>
      <el-table-column prop="submitTime" label="提交时间" width="165">
        <template #default="{ row }">{{ row.submitTime || '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="100" align="center">
        <template #default="{ row }">
          <el-button
            type="text"
            size="mini"
            :disabled="!row.answers"
            @click="openDetail(row)"
          >
            查看答卷
          </el-button>
        </template>
      </el-table-column>
    </pro-table>

    <!-- 答卷详情：只读回显，复用答卷端的渲染器 -->
    <el-drawer
      :visible.sync="detailVisible"
      :title="detailTitle"
      size="720px"
      destroy-on-close
    >
      <answer-sheet-viewer
        v-if="detailRow"
        :questions="detailQuestions"
        :answers="detailRow.answers || []"
      >
        <template #extra>
          <span class="query-page__detail-meta">
            {{ detailRow.schoolName }} · {{ detailRow.submitTime }}
          </span>
        </template>
      </answer-sheet-viewer>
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
 * 详情抽屉直接复用 AnswerSheetViewer —— 它内部就是答卷端的 QuestionRenderer
 * 的 disabled 模式，所以这里看到的排版和考生当时看到的完全一致。
 *
 * ⚠️ 数据是示例值。真实接口规划：
 *    GET /api/report/answers?questionnaireId=&realName=&city=&county=&page=&size=
 *    GET /api/report/answer/{userId}/{questionnaireId}   （整卷明细）
 *    GET /api/question/list?questionnaireId=             （渲染题干需要题目定义）
 *
 * 导出目前在前端按当前筛选结果生成 CSV（带 BOM，Excel 直接打开不乱码）；
 * 接真实接口后数据量变大了，应改走后端导出（survey-common 的 ExcelUtils 已就绪）。
 */
import PageHeader from '@/components/base/PageHeader.vue'
import QueryBar from '@/components/base/QueryBar.vue'
import ProTable from '@/components/base/ProTable.vue'
import AreaCascader from '@/components/biz/AreaCascader.vue'
import AnswerSheetViewer from '@/components/biz/AnswerSheetViewer.vue'

export default {
  name: 'AnswerManageView',

  components: { PageHeader, QueryBar, ProTable, AreaCascader, AnswerSheetViewer },

  data () {
    return {
      loading: false,
      page: 1,
      pageSize: 10,

      query: { questionnaireId: null, realName: '', city: '', county: '' },

      questionnaires: [
        { id: 1, name: '小学学生问卷' },
        { id: 2, name: '初中学生问卷' },
        { id: 3, name: '小学教师问卷' }
      ],

      areas: [
        {
          value: '贵阳市', label: '贵阳市',
          children: [{ value: '南明区', label: '南明区' }, { value: '云岩区', label: '云岩区' }]
        },
        {
          value: '遵义市', label: '遵义市',
          children: [{ value: '红花岗区', label: '红花岗区' }]
        }
      ],

      // 渲染题干要用题目定义（answers 里只有 questionId + value）
      detailQuestions: [
        {
          id: 11, qNo: 'A1', title: '你的性别是？', qType: 1, isRequired: 1,
          options: [{ key: 'A', label: '男' }, { key: 'B', label: '女' }]
        },
        {
          id: 12, qNo: 'A2', title: '你平时主要通过哪些方式了解课外知识？', qType: 2, isRequired: 1,
          options: [
            { key: 'A', label: '课外书' },
            { key: 'B', label: '电视 / 网络视频' },
            { key: 'C', label: '家人讲述' },
            { key: 'D', label: '其他', isOther: true }
          ]
        },
        {
          id: 13, qNo: 'B1', section: '第二部分 学习感受',
          title: '你对学校课后服务的满意程度', qType: 3, isRequired: 1,
          options: [
            { key: '1', label: '很不满意' }, { key: '2', label: '不太满意' },
            { key: '3', label: '一般' }, { key: '4', label: '比较满意' }, { key: '5', label: '很满意' }
          ]
        },
        {
          id: 14, qNo: 'B2', title: '请对下列说法作出评价', qType: 5, isRequired: 1,
          matrixCfg: {
            rows: [{ key: 'r1', label: '我喜欢上学' }, { key: 'r2', label: '我能按时完成作业' }],
            cols: [{ key: 'A', label: '不同意' }, { key: 'B', label: '一般' }, { key: 'C', label: '同意' }]
          }
        }
      ],

      // TODO 接 GET /api/report/answers
      rows: [
        {
          id: 1, username: '20240101', realName: '张小明', schoolName: '贵阳市第一实验小学',
          city: '贵阳市', county: '南明区', questionnaireId: 1,
          submitTime: '2026-10-22 09:41',
          answers: [
            { questionId: 11, value: 'B' },
            { questionId: 12, value: ['A', 'C'] },
            { questionId: 13, value: '4' },
            { questionId: 14, value: { r1: 'C', r2: 'B' } }
          ]
        },
        {
          id: 2, username: '20240101', realName: '张小明', schoolName: '贵阳市第一实验小学',
          city: '贵阳市', county: '南明区', questionnaireId: 1,
          submitTime: '2026-10-22 10:05',
          answers: [
            { questionId: 11, value: 'B' },
            { questionId: 12, value: ['A', 'B', 'C'] },
            { questionId: 13, value: '5' }
          ]
        },
        {
          id: 3, username: '20240102', realName: '王小雨', schoolName: '南明区第二小学',
          city: '贵阳市', county: '南明区', questionnaireId: 1,
          submitTime: '2026-10-22 10:12',
          answers: [
            { questionId: 11, value: 'B' },
            { questionId: 12, value: ['other:家里长辈讲的故事'] }
          ]
        },
        {
          id: 4, username: '20240201', realName: '李思远', schoolName: '遵义市第十二中学',
          city: '遵义市', county: '红花岗区', questionnaireId: 2,
          submitTime: '2026-10-22 11:03',
          answers: [{ questionId: 11, value: 'A' }]
        },
        {
          id: 5, username: 'T2024001', realName: '陈老师', schoolName: '贵阳市第一实验小学',
          city: '贵阳市', county: '云岩区', questionnaireId: 3,
          submitTime: '', answers: null
        }
      ],

      detailVisible: false,
      detailRow: null
    }
  },

  computed: {
    filteredRows () {
      const q = this.query
      return this.rows.filter(row => {
        if (q.questionnaireId && row.questionnaireId !== q.questionnaireId) return false
        if (q.realName && row.realName.indexOf(q.realName) === -1) return false
        if (q.city && row.city !== q.city) return false
        if (q.county && row.county !== q.county) return false
        return true
      })
    },

    pageRows () {
      const start = (this.page - 1) * this.pageSize
      return this.filteredRows.slice(start, start + this.pageSize)
    },

    detailTitle () {
      if (!this.detailRow) return '答卷详情'
      return this.detailRow.realName + ' · ' + this.qnName(this.detailRow.questionnaireId)
    }
  },

  methods: {
    qnName (id) {
      const qn = this.questionnaires.find(item => item.id === id)
      return qn ? qn.name : '问卷 #' + id
    },

    search () {
      this.page = 1
      this.$message.success('已筛选（示例数据，未请求后端）')
    },

    reset () {
      this.query = { questionnaireId: null, realName: '', city: '', county: '' }
      this.page = 1
    },

    openDetail (row) {
      this.detailRow = row
      this.detailVisible = true
    },

    exportCsv () {
      const header = ['账号', '姓名', '学校', '地区', '问卷', '提交时间']
      const escape = v => '"' + String(v == null ? '' : v).replace(/"/g, '""') + '"'
      const lines = this.filteredRows.map(row => [
        row.username,
        row.realName,
        row.schoolName,
        (row.city || '') + (row.county ? ' / ' + row.county : ''),
        this.qnName(row.questionnaireId),
        row.submitTime || ''
      ])
      const csv = '\ufeff' + [header, ...lines].map(cols => cols.map(escape).join(',')).join('\r\n')
      const now = new Date()
      const stamp = `${now.getFullYear()}${String(now.getMonth() + 1).padStart(2, '0')}${String(now.getDate()).padStart(2, '0')}${String(now.getHours()).padStart(2, '0')}${String(now.getMinutes()).padStart(2, '0')}${String(now.getSeconds()).padStart(2, '0')}`
      const link = document.createElement('a')
      link.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
      link.download = `答卷列表-${stamp}.csv`
      link.click()
      URL.revokeObjectURL(link.href)
      this.$message.success(`已导出 ${lines.length} 条`)
    }
  }
}
</script>

<style scoped>
.query-page__count {
  font-size: 12px;
  color: #909399;
}

.query-page__detail-meta {
  font-size: 12px;
  color: #909399;
}
</style>

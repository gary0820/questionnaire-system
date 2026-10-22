<template>
  <div class="analysis">
    <page-header
      title="可视化分析"
      desc="单题分布、量表均值、区域横向对比。默认取每人每卷最后一次提交，重答不会把分母放大。"
    >
      <template #actions>
        <el-select v-model="questionnaireId" size="small" style="width: 180px" @change="onQuestionnaireChange">
          <el-option v-for="item in questionnaires" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="questionId" size="small" style="width: 240px" @change="onQuestionChange">
          <el-option
            v-for="item in currentQuestions"
            :key="item.id"
            :label="item.qNo + ' ' + shortTitle(item.title)"
            :value="item.id"
          />
        </el-select>
      </template>
    </page-header>

    <!-- 题干卡 -->
    <section-card :title="currentQuestion.qNo + ' 题'" :desc="currentQuestion.title">
      <template #extra>
        <el-tag size="small" type="info">{{ typeLabel }}</el-tag>
        <el-tag v-if="currentQuestion.isRequired" size="small" type="danger">必答</el-tag>
      </template>

      <div class="analysis__meta">
        <div class="analysis__meta-item">
          <span class="analysis__meta-label">样本量</span>
          <span class="analysis__meta-value">{{ sampleSize }}</span>
        </div>
        <div class="analysis__meta-item">
          <span class="analysis__meta-label">未作答</span>
          <span class="analysis__meta-value">{{ missingCount }}</span>
        </div>
        <div class="analysis__meta-item">
          <span class="analysis__meta-label">作答率</span>
          <span class="analysis__meta-value">{{ answerRate }}%</span>
        </div>
        <div v-if="isScale" class="analysis__meta-item">
          <span class="analysis__meta-label">均值</span>
          <span class="analysis__meta-value analysis__meta-value--strong">{{ scaleMean }}</span>
        </div>
      </div>

      <el-alert
        v-if="isMatrix"
        type="info"
        :closable="false"
        show-icon
        title="矩阵题按「行」出分布"
        description="矩阵题的答案是 { 行: 列 } 的对象，不能像单选那样直接汇总成一个分布。这里先给出整体提示，实际统计接口会按行返回每一行的列分布。"
        class="analysis__alert"
      />
    </section-card>

    <!-- 分布图 + 明细表 -->
    <el-row v-if="!isMatrix" :gutter="16">
      <el-col :span="12">
        <chart-panel title="选项分布" desc="条形长度 = 选择人数，右侧标注占比">
          <option-bar-chart :options="distribution" :height="300" />
        </chart-panel>
      </el-col>

      <el-col :span="12">
        <section-card title="选项明细" desc="分母是答卷数，不是勾选总数（多选题特别注意）">
          <pro-table
            :data="distribution"
            :total="distribution.length"
            :show-pager="false"
            :page-size="distribution.length || 1"
            :index="false"
          >
            <el-table-column prop="key" label="选项" width="70" />
            <el-table-column prop="label" label="内容" min-width="160" show-overflow-tooltip />
            <el-table-column prop="count" label="人数" width="90" align="right" />
            <el-table-column prop="ratio" label="占比" width="80" align="right">
              <template #default="{ row }">{{ row.ratio }}%</template>
            </el-table-column>
          </pro-table>
        </section-card>
      </el-col>
    </el-row>

    <!-- 多选提示 -->
    <el-alert
      v-if="isMultiple"
      type="warning"
      :closable="false"
      show-icon
      title="多选题的各选项占比之和会超过 100%"
      description="因为一个人可以同时选多项。这是正常的，不是数据错误。如果要算「勾选总数」作分母，需要后端另出一个口径。"
    />
  </div>
</template>

<script>
/**
 * 可视化分析
 *
 * 交互：选问卷 → 选题目 → 看这一题的分布。
 * 图表用 OptionBarChart（横向条形），因为选项文字长，竖排柱状图的 x 轴标签会挤成一团。
 *
 * ⚠️ 关键口径：多选题的分母是「答卷数」，不是「勾选总数」。
 *    所以各选项占比加起来会超过 100%，这不是 bug。
 *
 * ⚠️ 数据是示例值。真实接口规划：
 *    GET /api/report/question?questionnaireId=&questionId=
 *    返回 { sampleSize, missing, options: [{key,label,count,ratio}] }
 */
import PageHeader from '@/components/base/PageHeader.vue'
import SectionCard from '@/components/base/SectionCard.vue'
import ProTable from '@/components/base/ProTable.vue'
import ChartPanel from '@/components/chart/ChartPanel.vue'
import OptionBarChart from '@/components/chart/OptionBarChart.vue'

import { Q_TYPE, Q_TYPE_LABEL } from '@shared/question'

export default {
  name: 'VisualAnalysisView',

  components: { PageHeader, SectionCard, ProTable, ChartPanel, OptionBarChart },

  data () {
    return {
      questionnaireId: 1,
      questionId: 12,
      sampleSize: 183542,
      missingCount: 4021,

      questionnaires: [
        { id: 1, name: '小学学生问卷' },
        { id: 2, name: '初中学生问卷' }
      ],

      // 题目定义 + 该题的示例统计结果，按题目 id 索引
      questions: {
        1: [
          {
            id: 12, qNo: 'A2', qType: Q_TYPE.MULTIPLE, isRequired: 1,
            title: '你平时主要通过哪些方式了解课外知识？（可多选）',
            options: [
              { key: 'A', label: '课外书', count: 116047, ratio: 63.2 },
              { key: 'B', label: '电视 / 网络视频', count: 97094, ratio: 52.9 },
              { key: 'C', label: '家人讲述', count: 48638, ratio: 26.5 },
              { key: 'D', label: '其他', count: 7341, ratio: 4.0 }
            ]
          },
          {
            id: 13, qNo: 'B1', qType: Q_TYPE.SCALE, isRequired: 1,
            title: '你对学校课后服务的满意程度',
            options: [
              { key: '1', label: '很不满意', count: 8120, ratio: 4.4 },
              { key: '2', label: '不太满意', count: 18420, ratio: 10.0 },
              { key: '3', label: '一般', count: 52310, ratio: 28.5 },
              { key: '4', label: '比较满意', count: 68240, ratio: 37.2 },
              { key: '5', label: '很满意', count: 36452, ratio: 19.9 }
            ]
          },
          {
            id: 14, qNo: 'B2', qType: Q_TYPE.MATRIX, isRequired: 1,
            title: '请对下列说法作出评价',
            options: []
          }
        ],
        2: [
          {
            id: 21, qNo: 'A1', qType: Q_TYPE.SINGLE, isRequired: 1,
            title: '你所在年级是？',
            options: [
              { key: 'A', label: '七年级', count: 31200, ratio: 33.1 },
              { key: 'B', label: '八年级', count: 32400, ratio: 34.4 },
              { key: 'C', label: '九年级', count: 30600, ratio: 32.5 }
            ]
          }
        ]
      }
    }
  },

  computed: {
    currentQuestions () {
      return this.questions[this.questionnaireId] || []
    },

    currentQuestion () {
      return this.currentQuestions.find(item => item.id === this.questionId) || {}
    },

    isMatrix () {
      return Number(this.currentQuestion.qType) === Q_TYPE.MATRIX
    },

    isMultiple () {
      return Number(this.currentQuestion.qType) === Q_TYPE.MULTIPLE
    },

    isScale () {
      return Number(this.currentQuestion.qType) === Q_TYPE.SCALE
    },

    typeLabel () {
      return Q_TYPE_LABEL[this.currentQuestion.qType] || '未知'
    },

    distribution () {
      return (this.currentQuestion.options || []).map(item => ({
        key: item.key,
        label: item.label,
        count: item.count,
        ratio: item.ratio
      }))
    },

    answerRate () {
      if (!this.sampleSize) return 0
      return Math.round(((this.sampleSize - this.missingCount) / this.sampleSize) * 1000) / 10
    },

    /** 量表均值：按选项 key 当分值算（key 是 1..5） */
    scaleMean () {
      const list = this.currentQuestion.options || []
      const total = list.reduce((sum, item) => sum + Number(item.key) * item.count, 0)
      const people = list.reduce((sum, item) => sum + item.count, 0)
      if (!people) return '—'
      return (total / people).toFixed(2)
    }
  },

  methods: {
    shortTitle (title) {
      return title.length > 16 ? title.slice(0, 16) + '…' : title
    },

    onQuestionnaireChange () {
      const list = this.questions[this.questionnaireId] || []
      this.questionId = list.length ? list[0].id : null
    },

    onQuestionChange () {
      // TODO 这里换成 GET /api/report/question?questionnaireId=&questionId=
      this.$message.success('已切换题目（示例数据）')
    }
  }
}
</script>

<style scoped>
.analysis__meta {
  display: flex;
  gap: 36px;
  padding: 4px 0 12px;
}

.analysis__meta-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.analysis__meta-label {
  font-size: 12px;
  color: #909399;
}

.analysis__meta-value {
  font-size: 18px;
  color: #303133;
  font-variant-numeric: tabular-nums;
}

.analysis__meta-value--strong {
  color: #409eff;
  font-weight: 600;
}

.analysis__alert {
  margin-top: 4px;
}
</style>

<template>
  <div class="export-page">
    <page-header
      title="数据导出"
      desc="明细与统计报表导出。数据量大，走异步任务，不阻塞浏览器。"
    >
      <template #actions>
        <el-button size="small" icon="el-icon-refresh" @click="reload">刷新</el-button>
      </template>
    </page-header>

    <!-- 新建导出 -->
    <section-card title="新建导出" desc="提交后在下方任务列表里下载">
      <el-form :inline="true" size="small" class="export-page__form" @submit.native.prevent>
        <el-form-item label="问卷">
          <el-select v-model="form.questionnaireId" placeholder="请选择" style="width: 200px">
            <el-option v-for="item in questionnaires" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="范围">
          <el-select v-model="form.city" placeholder="全省" clearable style="width: 160px">
            <el-option v-for="area in cities" :key="area" :label="area" :value="area" />
          </el-select>
        </el-form-item>

        <el-form-item label="内容">
          <el-checkbox-group v-model="form.kinds">
            <el-checkbox label="detail">答卷明细</el-checkbox>
            <el-checkbox label="stat">按题统计</el-checkbox>
            <el-checkbox label="missing">未提交名单</el-checkbox>
          </el-checkbox-group>
        </el-form-item>

        <el-form-item label="格式">
          <el-radio-group v-model="form.format">
            <el-radio-button label="xlsx">xlsx</el-radio-button>
            <el-radio-button label="csv">csv</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="creating" @click="create">创建导出任务</el-button>
        </el-form-item>
      </el-form>

      <p class="export-page__hint">
        明细导出会按「每人每卷最后一次」去重；需要历史提交请用数据查询逐条查看。
      </p>
    </section-card>

    <!-- 任务列表 -->
    <pro-table
      :data="tasks"
      :total="tasks.length"
      :show-pager="false"
      :page-size="tasks.length || 1"
    >
      <template #toolbar>
        <span class="export-page__count">共 {{ tasks.length }} 个任务</span>
      </template>

      <el-table-column prop="fileName" label="文件名" min-width="280" show-overflow-tooltip />
      <el-table-column label="内容" width="150">
        <template #default="{ row }">
          <el-tag
            v-for="kind in row.kinds"
            :key="kind"
            size="mini"
            class="export-page__kind"
          >{{ kindLabel(kind) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <status-tag :value="row.status" :map="statusMap" />
        </template>
      </el-table-column>
      <el-table-column label="行数" width="100" align="right">
        <template #default="{ row }">
          {{ row.rows === null ? '—' : row.rows.toLocaleString('zh-CN') }}
        </template>
      </el-table-column>
      <el-table-column prop="size" label="大小" width="100" align="right" />
      <el-table-column prop="creator" label="创建人" width="110" />
      <el-table-column prop="createTime" label="创建时间" width="165" />
      <el-table-column label="操作" width="130" align="center">
        <template #default="{ row }">
          <el-button
            type="text"
            size="mini"
            :disabled="row.status !== 2"
            @click="download(row)"
          >
            下载
          </el-button>
          <confirm-button
            text="删除"
            message="只删除导出文件，不影响任何业务数据。"
            @confirm="removeTask(row)"
          />
        </template>
      </el-table-column>
    </pro-table>
  </div>
</template>

<script>
/**
 * 数据导出
 *
 * 为什么是"异步任务"而不是点一下直接下载：
 * 全省 27 万人的明细导出来是几十万行、上百 MB，同步生成会把网关超时、
 * 把浏览器卡死。所以流程是「提交任务 → 后台生成 → 列表里下载」。
 *
 * ⚠️ 数据是示例值。真实接口规划：
 *    GET    /api/report/export/tasks
 *    POST   /api/report/export            （返回 taskId，后台异步生成）
 *    GET    /api/report/export/{id}/file   （下载）
 *    DELETE /api/report/export/{id}
 */
import PageHeader from '@/components/base/PageHeader.vue'
import SectionCard from '@/components/base/SectionCard.vue'
import ProTable from '@/components/base/ProTable.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'

export default {
  name: 'DataExportView',

  components: { PageHeader, SectionCard, ProTable, StatusTag, ConfirmButton },

  data () {
    return {
      creating: false,

      // 状态：0 排队 / 1 生成中 / 2 已完成 / 3 失败
      statusMap: {
        0: ['排队中', 'info'],
        1: ['生成中', 'warning'],
        2: ['已完成', 'success'],
        3: ['失败', 'danger']
      },

      questionnaires: [
        { id: 1, name: '小学学生问卷' },
        { id: 2, name: '初中学生问卷' },
        { id: 3, name: '小学教师问卷' }
      ],

      cities: ['贵阳市', '遵义市', '六盘水市', '安顺市', '毕节市', '铜仁市', '黔西南州', '黔东南州', '黔南州'],

      form: {
        questionnaireId: 1,
        city: '',
        kinds: ['detail'],
        format: 'xlsx'
      },

      tasks: [
        {
          id: 3, fileName: '小学学生问卷_答卷明细_20261022_1142.xlsx',
          kinds: ['detail'], status: 2, rows: 183542, size: '42.6 MB',
          creator: 'admin', createTime: '2026-10-22 11:42'
        },
        {
          id: 2, fileName: '小学学生问卷_按题统计_20261022_0930.xlsx',
          kinds: ['stat'], status: 2, rows: 41, size: '18 KB',
          creator: 'admin', createTime: '2026-10-22 09:30'
        },
        {
          id: 1, fileName: '小学学生问卷_未提交名单_20261022_0905.xlsx',
          kinds: ['missing'], status: 1, rows: null, size: '—',
          creator: 'admin', createTime: '2026-10-22 09:05'
        }
      ]
    }
  },

  methods: {
    kindLabel (kind) {
      const map = { detail: '答卷明细', stat: '按题统计', missing: '未提交名单' }
      return map[kind] || kind
    },

    create () {
      if (!this.form.questionnaireId) {
        this.$message.warning('请先选择问卷')
        return
      }
      if (!this.form.kinds.length) {
        this.$message.warning('请至少选择一种导出内容')
        return
      }

      this.creating = true
      setTimeout(() => {
        this.creating = false
        const qn = this.questionnaires.find(item => item.id === this.form.questionnaireId)
        const stamp = new Date().toISOString().slice(0, 16).replace(/[-:T]/g, '')
        this.tasks.unshift({
          id: Date.now(),
          fileName: qn.name + '_导出_' + stamp + '.' + this.form.format,
          kinds: this.form.kinds.slice(),
          status: 0,
          rows: null,
          size: '—',
          creator: this.$store.getters.displayName || 'admin',
          createTime: new Date().toISOString().slice(0, 16).replace('T', ' ')
        })
        this.$message.success('任务已创建（示例，不会真的生成文件）')
      }, 500)
    },

    download (row) {
      this.$message.success('开始下载「' + row.fileName + '」（示例）')
    },

    removeTask (row) {
      const index = this.tasks.findIndex(item => item.id === row.id)
      if (index > -1) this.tasks.splice(index, 1)
      this.$message.success('已删除任务（本地示例数据）')
    },

    reload () {
      this.$message.success('已刷新（示例数据）')
    }
  }
}
</script>

<style scoped>
.export-page__form {
  margin-bottom: 4px;
}

.export-page__hint {
  margin: 0 0 4px;
  font-size: 12px;
  color: #c0c4cc;
  line-height: 1.7;
}

.export-page__count {
  font-size: 12px;
  color: #909399;
}

.export-page__kind {
  margin-right: 4px;
}
</style>

<template>
  <exam-layout hero-icon="el-icon-edit-outline" hero-title="选择本次要填写的问卷"
    hero-sub="请确认下方信息后选择问卷，点击「开始答题」进入填答">
    <div class="exam-card">
      <!--
        没有可答的问卷：给一句说清楚的话，而不是空白页。
        空白页用户只会以为页面坏了，反复刷新 —— 机房公用电脑最耗时间。
      -->
      <el-empty v-if="!loading && list.length === 0" description="暂无可填写的问卷，请联系所在学校"></el-empty>

      <el-radio-group v-else v-loading="loading" v-model="selectedId" class="list">
        <el-radio
          v-for="(item, idx) in list"
          :key="item.questionnaireId"
          :label="item.questionnaireId"
          class="item"
          :style="{ animationDelay: (idx * 0.08) + 's' }"
        >
          <span class="item-body">
            <span class="item-accent"></span>
            <span class="item-badge">{{ idx + 1 }}</span>
            <span class="item-texts">
              <span class="item-title">{{ itemTitle(item) }}</span>
              <span class="item-role">{{ item.roleName }}</span>
            </span>
            <span class="item-check"><i class="el-icon-check"></i></span>
          </span>
        </el-radio>
      </el-radio-group>

      <gradient-button :disabled="!selectedId" :loading="submitting" @click="start">
        <span v-if="!submitting">开始答题<i class="el-icon-right g-arrow"></i></span>
      </gradient-button>
      <p class="tip">答题过程中请勿刷新或关闭页面</p>
    </div>
  </exam-layout>
</template>

<script>
import ExamLayout from '@/components/ExamLayout.vue'
import GradientButton from '@/components/GradientButton.vue'
import { fetchMyQuestionnaires } from '@/api/exam'

export default {
  name: 'ExamQuestionnairePicker',

  components: { ExamLayout, GradientButton },

  data () {
    return {
      loading: false,
      submitting: false,
      // 我可答的问卷：[{ roleId, roleCode, roleName, questionnaireId }]
      list: [],
      // 选中的问卷 id。null = 还没选
      //
      // 用 el-radio-group 而不是 el-select：问卷是卡片式的选择，
      // 一个下拉框里挤三四条也看不清每条是什么。
      selectedId: null
    }
  },

  created () {
    this.load()
  },

  methods: {
    async load () {
      this.loading = true
      try {
        this.list = (await fetchMyQuestionnaires() || [])
          .filter(item => item && item.status === 1)
        // 只有一个可选项时直接选中：多数身份只挂一套卷，
        // 让用户点一次没有信息量的选择，不如替他省掉。
        if (this.list.length === 1) {
          this.selectedId = this.list[0].questionnaireId
        }
      } catch (e) {
        // 提示语已由 request.js 统一弹出，这里留空即可
      } finally {
        this.loading = false
      }
    },

    /**
     * 问卷的显示名。
     *
     * auth 的 /exam/my-questionnaires 已接 question 的批量换名接口，
     * 后端只下发已发布问卷；question 服务不可用时接口失败关闭，不会混入草稿或归档。
     */
    itemTitle (item) {
      return item.questionnaireName || '未命名问卷'
    },

    async start () {
      if (!this.selectedId) {
        return
      }
      this.submitting = true
      try {
        // 走 store 的 action 而不是直接调 api：
        // action 里选完会顺带刷新一次 profile，把新的 questionnaireId 拉回来。
        // 不刷的话 store 里 questionnaireId 还是 null，路由守卫会以为没选卷，
        // 点了「开始答题」又被弹回这一页。
        await this.$store.dispatch('selectQuestionnaire', this.selectedId)
        this.$router.replace('/')
      } catch (e) {
        // 提示语已由 request.js 统一弹出
      } finally {
        this.submitting = false
      }
    }
  }
}
</script>

<style scoped>
.list {
  display: flex;
  flex-direction: column;
  width: 100%;
}
.item {
  width: 100%;
  margin: 0 0 12px 0 !important;
  padding: 0 !important;
  border: 1.5px solid #e8edf5 !important;
  border-radius: 14px !important;
  background: #fbfcfe;
  transition: all 0.22s ease;
  display: block !important;
  height: auto !important;
  overflow: hidden;
  animation: item-in 0.45s ease both;
}
@keyframes item-in {
  from { opacity: 0; transform: translateY(18px); }
  to { opacity: 1; transform: translateY(0); }
}
.item:hover {
  border-color: rgba(47, 107, 255, 0.55) !important;
  background: #fff;
  transform: translateY(-2px);
  box-shadow: 0 10px 24px rgba(47, 107, 255, 0.14);
}
.item.is-checked {
  border-color: #2f6bff !important;
  background: linear-gradient(135deg, rgba(47, 107, 255, 0.06), rgba(54, 207, 201, 0.06));
  box-shadow: 0 10px 26px rgba(47, 107, 255, 0.18);
}
/* 隐藏原生圆点，选择态交给整张卡片表达 */
.item ::v-deep .el-radio__input {
  display: none;
}
.item ::v-deep .el-radio__label {
  padding: 0;
  width: 100%;
  font-size: 14px;
  color: inherit;
}
.item-body {
  display: flex;
  align-items: center;
  padding: 16px 16px 16px 0;
  cursor: pointer;
  position: relative;
}
/* 选中时的左侧渐变竖条 */
.item-accent {
  flex: 0 0 4px;
  align-self: stretch;
  background: transparent;
  transition: background 0.22s ease;
}
.item.is-checked .item-accent {
  background: linear-gradient(180deg, #2f6bff, #36cfc9);
}
.item-badge {
  flex: 0 0 40px;
  height: 40px;
  border-radius: 12px;
  background: linear-gradient(135deg, rgba(47, 107, 255, 0.10), rgba(54, 207, 201, 0.12));
  color: #2f6bff;
  font-weight: 700;
  font-size: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 14px;
  transition: all 0.22s ease;
}
.item.is-checked .item-badge {
  background: linear-gradient(135deg, #2f6bff, #36cfc9);
  color: #fff;
  box-shadow: 0 6px 14px rgba(47, 107, 255, 0.35);
}
.item-texts {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.item-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
  line-height: 1.4;
}
.item.is-checked .item-title {
  color: #2f6bff;
}
.item-role {
  font-size: 12px;
  color: #8a97ad;
  margin-top: 3px;
}
.item-check {
  flex: 0 0 22px;
  height: 22px;
  border-radius: 50%;
  border: 1.5px solid #d6dee9;
  color: transparent;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  margin-left: 12px;
  transition: all 0.22s ease;
}
.item.is-checked .item-check {
  border-color: transparent;
  background: linear-gradient(135deg, #2f6bff, #36cfc9);
  color: #fff;
  transform: scale(1.08);
  animation: pop 0.25s ease;
}
@keyframes pop {
  0% { transform: scale(0.6); }
  70% { transform: scale(1.2); }
  100% { transform: scale(1.08); }
}
.tip {
  margin: 12px 0 0;
  text-align: center;
  font-size: 12px;
  color: #a5b0c2;
}

@media (max-width: 640px) {
  .item {
    margin-bottom: 10px !important;
    border-radius: 12px !important;
  }
  .item-body {
    padding: 13px 13px 13px 0;
  }
  .item-badge {
    flex-basis: 36px;
    height: 36px;
    margin: 0 10px;
    border-radius: 10px;
    font-size: 15px;
  }
  .item-title {
    font-size: 14px;
    line-height: 1.5;
  }
  .item-role {
    line-height: 1.5;
  }
  .item-check {
    margin-left: 8px;
  }
}

/* 触屏设备上 :hover 会粘住，避免点过卡片后它一直保持上浮状态。 */
@media (hover: none) {
  .item:hover {
    transform: none;
    box-shadow: none;
  }
  .item.is-checked:hover {
    box-shadow: 0 10px 26px rgba(47, 107, 255, 0.18);
  }
}
</style>

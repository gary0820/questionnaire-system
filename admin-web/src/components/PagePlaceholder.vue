<template>
  <el-card shadow="never" class="placeholder">
    <div class="head">
      <span class="title">{{ title }}</span>
      <el-tag size="small" type="warning">{{ phase }}</el-tag>
    </div>

    <p class="desc">{{ desc }}</p>

    <div class="todo-title">这一页要做的事</div>
    <ul class="todo">
      <li v-for="(p, i) in points" :key="i">{{ p }}</li>
    </ul>

    <p class="foot">
      占位页 —— 路由、菜单、面包屑、浏览器标签都已接好，
      真正的业务内容按上表的阶段填进本文件即可。
    </p>
  </el-card>
</template>

<script>
/**
 * 通用占位页。
 *
 * 为什么先做占位而不是等业务代码一起写：
 * 1.6 的验收标志是「能点进每个空页面、换低权限账号菜单自动变少」，
 * 它验的是**框架**，不是业务。先把 7 个页面挂上路由，框架就定型了；
 * 之后每个页面单独往里填，互不干扰，也不会再动路由结构。
 */
export default {
  name: 'PagePlaceholder',
  props: {
    title: { type: String, required: true },
    phase: { type: String, default: '' },
    desc: { type: String, default: '' },
    points: { type: Array, default: () => [] }
  }
}
</script>

<style scoped>
.placeholder {
  min-height: 320px;
}

.head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.title {
  font-size: 17px;
  font-weight: 500;
  color: #303133;
}

.desc {
  color: #606266;
  font-size: 14px;
  line-height: 1.7;
  margin: 0 0 18px;
}

.todo-title {
  font-size: 13px;
  color: #909399;
  margin-bottom: 6px;
}

.todo {
  margin: 0 0 20px;
  padding-left: 20px;
  color: #606266;
  font-size: 14px;
  line-height: 1.9;
}

.foot {
  font-size: 12px;
  color: #c0c4cc;
  border-top: 1px dashed #ebeef5;
  padding-top: 12px;
  margin: 0;
  line-height: 1.7;
}
</style>

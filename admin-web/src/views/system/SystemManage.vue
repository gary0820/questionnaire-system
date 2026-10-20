<template>
  <page-placeholder
    title="系统管理"
    phase="阶段 4"
    desc="账号、角色与操作日志。这一页只对管理员开放，是整套权限体系的入口。"
    :points="[
      '用户管理：新建 / 停用 / 重置密码，分配角色（admin 全权 / viewer 只读）',
      '权限模型：所有后台账号都能看全部数据，区别只在能不能改（2026-10-19 取消辖区限权）',
      '操作日志：谁在什么时候改了题库、导了数据',
      '⚠ 停用、改密码时必须顺手删掉该用户 Redis 里的会话，否则旧 token 到 12 小时才失效'
    ]"
  />
</template>

<script>
import PagePlaceholder from '@/components/PagePlaceholder.vue'

export default {
  name: 'SystemManageView',
  components: { PagePlaceholder }
}
</script>

<template>
  <div class="sync-panel">
    <div class="sync-panel__main">
      <div class="sync-panel__title">
        登录凭证缓存
        <el-tag v-if="count" size="mini" type="info">{{ count }} 个账号</el-tag>
      </div>

      <ul class="sync-panel__points">
        <li>把答卷者账号的口令摘要同步到 Redis，登录时<b>跳过 BCrypt 校验</b>（每次约 100ms）。</li>
        <li>缓存里只存 HMAC 摘要，不存明文；服务端密钥不在 Redis 里。</li>
        <li>增删改用户、重置密码后需要重新同步一次，否则新口令登不上。</li>
      </ul>

      <div v-if="result" class="sync-panel__result">
        <i class="el-icon-success"></i>
        已同步 <b>{{ result.synced }}</b> 条
        <span v-if="result.durationMs">· 耗时 {{ formatDuration(result.durationMs) }}</span>
        <span v-if="result.at">· {{ result.at }}</span>
      </div>
    </div>

    <div class="sync-panel__action">
      <el-button
        type="primary"
        :loading="loading"
        :disabled="disabled"
        icon="el-icon-refresh"
        @click="$emit('sync')"
      >
        {{ loading ? '同步中…' : '同步到 Redis' }}
      </el-button>
      <span class="sync-panel__tip">可重复执行，幂等</span>
    </div>
  </div>
</template>

<script>
/**
 * 同步 Redis 面板
 *
 * 为什么这个按钮值得单独做一块 UI 而不是塞进工具栏：
 * 它是一次"全量刷缓存"的高影响操作，管理员必须知道三件事 ——
 *   ① 它做什么（刷口令摘要，让登录跳过 BCrypt）
 *   ② 什么时候要按（增改用户、重置密码之后）
 *   ③ 按了会不会出事（幂等、可重跑、不存明文）
 * 塞进一排小按钮里，这三点永远说不清。
 *
 * ⚠️ 组件的 assumptions：
 *    后端接口 POST /api/user/sync-redis 返回 { synced, durationMs }。
 *    如果实现方改了字段名，只需要改这里的展示，不影响调用。
 */
export default {
  name: 'SyncRedisPanel',

  props: {
    loading: { type: Boolean, default: false },
    /** 参与同步的账号数（可选，仅用于展示） */
    count: { type: Number, default: 0 },
    /** 最近一次同步结果 { synced, durationMs, at } */
    result: { type: Object, default: null },
    disabled: { type: Boolean, default: false }
  },

  methods: {
    formatDuration (ms) {
      if (ms < 1000) return ms + ' ms'
      return (ms / 1000).toFixed(1) + ' s'
    }
  }
}
</script>

<style scoped>
.sync-panel {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
  padding: 16px 18px;
  background: #fff;
  border-radius: 8px;
  border: 1px solid #ebeef5;
}

.sync-panel__main {
  min-width: 0;
}

.sync-panel__title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.sync-panel__points {
  margin: 8px 0 0;
  padding-left: 18px;
  font-size: 12px;
  color: #909399;
  line-height: 1.9;
}

.sync-panel__result {
  margin-top: 10px;
  font-size: 13px;
  color: #67c23a;
}

.sync-panel__result b {
  font-size: 15px;
  padding: 0 2px;
}

.sync-panel__result span {
  color: #909399;
  font-size: 12px;
}

.sync-panel__action {
  flex: none;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
}

.sync-panel__tip {
  font-size: 12px;
  color: #c0c4cc;
}
</style>

<script setup lang="ts">
// TODO: 接入 InstanceQueryService.startInstance / stopInstance / restartInstance
//       + 任务化(可选 TaskHandler)做带超时的重启编排
</script>

<template>
  <div class="placeholder-view">
    <div class="title">🔄 重启管理</div>
    <div class="hint">
      安全启停实例: 启动 / 停止 / 重启 / 强制终止。
      <br />数据源: InstanceQueryService.{start|stop|restart}Instance(id)
      <br />建议: 长操作走 TaskHandler 异步化,前端轮询任务状态
    </div>
  </div>
</template>

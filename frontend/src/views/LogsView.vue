<script setup lang="ts">
// TODO: 接入 InstanceQueryService.getInstanceLogs(id, lines) + tailFile 长轮询
</script>

<template>
  <div class="placeholder-view">
    <div class="title">📜 日志</div>
    <div class="hint">
      实时展示实例日志,支持行数限制 / 关键字过滤 / 下载。
      <br />数据源: InstanceQueryService.getInstanceLogs(id, lines)
      <br />长轮询: InstanceFileService.tailFile 持续推进行号
    </div>
  </div>
</template>

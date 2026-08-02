<script setup lang="ts">
// TODO: 接入 HostQueryService.getHostResourceInfo(hostId) → CPU/内存/磁盘/网络曲线图
// 后端控制器待添加,推荐路径 /api/plugin/sdtd/host/{hostId}/resource
</script>

<template>
  <div class="placeholder-view">
    <div class="title">📊 系统监控</div>
    <div class="hint">
      实时展示主机 CPU / 内存 / 磁盘 / 网络。
      <br />数据源: HostQueryService.getHostResourceInfo(hostId)
      <br />待开发: 后端控制器 + 前端 ECharts 折线图
    </div>
  </div>
</template>

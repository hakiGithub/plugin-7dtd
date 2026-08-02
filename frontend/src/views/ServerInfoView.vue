<script setup lang="ts">
// TODO: 接入 InstanceQueryService.getInstanceById(instanceId) 展示实例详情
</script>

<template>
  <div class="placeholder-view">
    <div class="title">🖥️ 服务器信息</div>
    <div class="hint">
      展示当前实例的安装路径、运行模式 (Native / LinuxGSM / Docker)、
      端口、版本、运行时长等。
      <br />数据源: InstanceQueryService.getInstanceById(instanceId)
    </div>
  </div>
</template>

<script setup lang="ts">
// TODO: 接入 InstanceFileService + 7dtd SaveGame 目录:
//   - 列举存档 (listFiles "Saves")
//   - 下载备份 (downloadFile)
//   - 上传还原 (uploadLocalFile)
//   - 可选: 任务化压缩存档+上传到对象存储
</script>

<template>
  <div class="placeholder-view">
    <div class="title">💾 备份还原</div>
    <div class="hint">
      管理 7dtd 存档备份: 列举 / 下载 / 上传 / 还原。
      <br />数据源: InstanceFileService.listFiles / downloadFile / uploadLocalFile
      <br />注意: relativePath 相对游戏数据根目录,禁止 ".." (gotchas.md §7)
    </div>
  </div>
</template>

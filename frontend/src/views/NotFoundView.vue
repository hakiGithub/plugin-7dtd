<script setup lang="ts">
import { useRoute } from 'vue-router';
const route = useRoute();
</script>

<template>
  <div class="placeholder-view">
    <div class="title">404</div>
    <div class="hint">
      路径 <code>{{ route.path }}</code> 未匹配到任何视图。
      <br />请检查路由 path 是否与宿主 buildDefaultMenus 生成的菜单 path 对齐 (gotchas.md §2)。
    </div>
  </div>
</template>

<style scoped>
code { background: rgba(255,255,255,0.06); padding: 1px 6px; border-radius: 3px; }
</style>

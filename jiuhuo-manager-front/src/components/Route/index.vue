<template>
  <div class="app-container">{{ route.meta.title }}</div>
</template>
<script setup>
import { useRoute } from 'vue-router'

const route = useRoute()
</script>
<style lang="scss" scoped>
.app-container {
  margin-top: 10px;
  padding: 10px 20px 20px 20px;
  background-color: #fff;
}
</style>
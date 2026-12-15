<template>
  <div class="mt10">
    <el-tabs v-model="activeName" class="tabs">
      <el-tab-pane label="地理区域" :name="1"></el-tab-pane>
      <el-tab-pane label="国家" :name="2"></el-tab-pane>
      <el-tab-pane label="省/州" :name="3"></el-tab-pane>
      <el-tab-pane label="城市" :name="4"></el-tab-pane>
    </el-tabs>
    <Continent v-if="activeName === 1" />
    <Country v-else-if="activeName === 2" />
    <Province v-else-if="activeName === 3" />
    <City v-else-if="activeName === 4" />
  </div>
</template>
<script setup name="">
import Continent from './continent'
import Country from './country'
import Province from './province'
import City from './city'

// const { proxy } = getCurrentInstance()
const activeName = ref(1)
</script>
<style lang="scss" scoped>
  @import "@/assets/styles/variables.module.scss";

  .tabs {
    background-color: #fff;
    :deep(.el-tabs__header) {
      margin-bottom: 0;
      padding: 0 15px;
      border-bottom: 5px solid $bg-color;
    }
    :deep(.el-tabs__nav-wrap::after) {
      height: 1px;
      background: #fff;
    }
    :deep(.el-tabs__item) {
      font-weight: 700;
      height: 40px;
      line-height: 40px;
    }
    :deep(.el-tabs__active-bar) {
      height: 3px;
    }
  }
</style>

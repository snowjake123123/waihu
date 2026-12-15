<template>
  <div class="mt10">
    <el-tabs v-model="activeName" class="tabs">
      <el-tab-pane v-if="checkPermi(['sys:mail:setting:brand'])" label="品牌邮箱" :name="1"></el-tab-pane>
      <el-tab-pane v-if="checkPermi(['sys:mail:setting:exception'])" label="建档例外" :name="2"></el-tab-pane>
      <el-tab-pane v-if="checkPermi(['sys:mail:setting:limit'])" label="限制建档" :name="3"></el-tab-pane>
    </el-tabs>
    <Brand v-if="activeName === 1" />
    <Exception v-else-if="activeName === 2" />
    <Limit v-else-if="activeName === 3" />
  </div>
</template>
<script setup name="">
import Brand from './brand'
import Exception from './exception'
import Limit from './limit'
import { checkPermi } from '@/utils/permission'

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

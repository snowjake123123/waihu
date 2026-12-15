<template>
  <img :src="enableIcon" draggable="false" alt="">
</template>

<script setup>
import enableIcon from '@/assets/images/default_img.png'

</script>

<style lang="scss" scoped>
  img {
    max-width: 100%;
  }
</style>
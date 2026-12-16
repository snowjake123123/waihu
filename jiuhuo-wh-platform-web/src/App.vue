<template>
  <router-view />
</template>

<script>
/**
 * 全局弹窗兜底巡检：
 * 页面未被合成（标签页在后台、窗口被遮挡等）时浏览器会暂停帧推进，Element Plus 的
 * dialog 过渡可能永久卡住，表现为两种形态：
 *   1) overlay 卡在 dialog-fade-enter-from / leave-from 起始帧 —— 「取消后遮罩还在、整页点不动」
 *   2) overlay 已进入 *-active 阶段，但 CSS 动画时间恒定在第 0 帧 —— 弹窗完全不可见，
 *      页面被一层透明遮罩盖住，点击无反应（比形态 1 更隐蔽）
 * 这里在过渡停留超过 600ms 且动画时间不再推进时强制收尾。
 */
const STUCK_MS = 600
const FADE_CLASSES = [
  'dialog-fade-enter-from',
  'dialog-fade-enter-active',
  'dialog-fade-leave-from',
  'dialog-fade-leave-active'
]

export default {
  name: 'App',
  mounted() {
    this.stuckTimer = setInterval(this.sweepDialogOverlays, 500)
  },
  beforeUnmount() {
    if (this.stuckTimer) clearInterval(this.stuckTimer)
  },
  methods: {
    /**
     * 取 overlay 及其弹窗体上仍在运行的动画时间轴位置，用于判断动画是否停住。
     * @returns {number|null} 动画时间之和；没有运行中的动画时返回 null
     */
    runningAnimTime(el) {
      if (!el.getAnimations) return null
      const targets = [el, ...el.querySelectorAll('.el-dialog')]
      let total = 0
      let found = false
      targets.forEach(node => {
        if (!node.getAnimations) return
        node.getAnimations().forEach(anim => {
          if (anim.playState !== 'running') return
          found = true
          total += Number(anim.currentTime) || 0
        })
      })
      return found ? total : null
    },
    /**
     * 强制把 overlay 与弹窗体上的动画跳到终态（进入态直接可见，关闭态直接淡出）。
     */
    finishOverlayAnims(el) {
      if (!el.getAnimations) return
      const targets = [el, ...el.querySelectorAll('.el-dialog')]
      targets.forEach(node => {
        if (!node.getAnimations) return
        node.getAnimations().forEach(anim => {
          try {
            anim.finish()
          } catch (e) {
            /* 无限循环动画不能 finish，忽略即可 */
          }
        })
      })
    },
    sweepDialogOverlays() {
      const overlays = document.querySelectorAll('.el-overlay')
      const now = Date.now()
      overlays.forEach(el => {
        try {
          const cls = el.className || ''
          const leaving = cls.indexOf('dialog-fade-leave') >= 0
          const entering = cls.indexOf('dialog-fade-enter') >= 0
          if (!leaving && !entering) {
            el.__whFadeSince = 0
            el.__whAnimTime = null
            return
          }
          // 动画时间没有推进即视为卡住（正常播放时 currentTime 必然持续增长）
          const animTime = this.runningAnimTime(el)
          const frozen = animTime !== null && animTime === el.__whAnimTime
          el.__whAnimTime = animTime
          if (!el.__whFadeSince) {
            el.__whFadeSince = now
            return
          }
          if (now - el.__whFadeSince < STUCK_MS) return
          if (animTime !== null && !frozen) return
          el.__whFadeSince = 0
          el.__whAnimTime = null
          this.finishOverlayAnims(el)
          el.classList.remove(...FADE_CLASSES)
          if (leaving) {
            // 关闭动画卡死：直接隐藏，避免弹窗与遮罩挡在页面上
            el.style.display = 'none'
          }
        } catch (e) {
          // 兜底巡检本身不能因单元素异常而整体失效
          el.__whFadeSince = 0
          el.__whAnimTime = null
        }
      })
    }
  }
}
</script>

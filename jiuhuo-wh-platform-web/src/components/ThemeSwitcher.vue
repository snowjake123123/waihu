<template>
  <div ref="root" class="theme-switcher">
    <button
      class="theme-trigger"
      :class="{ open }"
      :title="'界面主题 · ' + current.name"
      aria-label="切换界面主题"
      @click="toggle"
    >
      <el-icon><Brush /></el-icon>
      <span class="trigger-chip" :style="{ background: current.brand }"></span>
    </button>

    <div v-if="open" class="theme-panel" role="dialog" aria-label="界面主题">
        <div class="panel-head">
          <div class="head-text">
            <div class="panel-title">界面主题</div>
            <div class="panel-sub">点击即刻切换，偏好保存在本机</div>
          </div>
          <span class="panel-badge" :style="{ background: current.soft, color: current.dark }">{{ current.name }}</span>
        </div>

        <div class="theme-grid">
          <button
            v-for="t in themes"
            :key="t.key"
            class="theme-item"
            :class="{ active: current.key === t.key }"
            @click="pick(t.key)"
          >
            <span
              class="swatch"
              :style="{ background: 'linear-gradient(135deg, ' + t.brand + ' 0%, ' + t.dark + ' 100%)' }"
            ></span>
            <span class="item-text">
              <b>{{ t.name }}</b>
              <i>{{ t.desc }}</i>
            </span>
            <el-icon v-if="current.key === t.key" class="tick"><Check /></el-icon>
          </button>
        </div>

        <div class="panel-foot">
          <span class="foot-dot" :style="{ background: current.brand }"></span>
          当前皮肤：{{ current.name }}（{{ current.desc }}）
        </div>
    </div>
  </div>
</template>

<script>
import { Brush, Check } from '@element-plus/icons-vue'
import { THEMES, getThemeKey, applyTheme } from '@/theme/themes'

export default {
  name: 'ThemeSwitcher',
  components: { Brush, Check },
  data() {
    const key = getThemeKey()
    return {
      open: false,
      themes: THEMES,
      current: THEMES.find(t => t.key === key) || THEMES[0]
    }
  },
  mounted() {
    document.addEventListener('mousedown', this.onDocClick)
    document.addEventListener('keydown', this.onEsc)
  },
  beforeUnmount() {
    document.removeEventListener('mousedown', this.onDocClick)
    document.removeEventListener('keydown', this.onEsc)
  },
  methods: {
    toggle() {
      this.open = !this.open
    },
    pick(key) {
      this.current = applyTheme(key)
      this.open = false
    },
    onDocClick(e) {
      if (!this.open) return
      const root = this.$refs.root
      if (root && !root.contains(e.target)) {
        this.open = false
      }
    },
    onEsc(e) {
      if (e.key === 'Escape') this.open = false
    }
  }
}
</script>

<style lang="scss" scoped>
.theme-switcher {
  position: relative;
  z-index: 30;
}

.theme-trigger {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  padding: 0;
  border: 1px solid var(--wh-border-light);
  border-radius: 10px;
  background: var(--wh-surface);
  box-shadow: var(--wh-shadow-xs);
  color: var(--wh-brand);
  cursor: pointer;
  transition:
    background-color var(--wh-duration) var(--wh-ease),
    border-color var(--wh-duration) var(--wh-ease),
    color var(--wh-duration) var(--wh-ease),
    box-shadow var(--wh-duration) var(--wh-ease);

  .el-icon {
    font-size: 18px;
    // 图标默认刷头朝上，这里上下翻转，让刷头朝下
    transform: scaleY(-1);
  }

  .trigger-chip {
    position: absolute;
    right: -3px;
    top: -3px;
    width: 10px;
    height: 10px;
    border: 2px solid var(--wh-surface);
    border-radius: 50%;
    transition: background-color 0.16s;
  }

  &:hover,
  &.open {
    border-color: rgba(var(--wh-brand-rgb), 0.4);
    background: var(--wh-brand-soft);
    box-shadow: 0 0 0 4px rgba(var(--wh-brand-rgb), 0.1);
  }
}

.theme-panel {
  position: absolute;
  top: calc(100% + 10px);
  right: 0;
  width: 320px;
  padding: 16px;
  border: 1px solid var(--wh-border-light);
  border-radius: 16px;
  background: var(--wh-surface);
  box-shadow: var(--wh-shadow-xl);
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;

  .head-text {
    min-width: 0;
  }

  .panel-title {
    color: var(--wh-text);
    font-size: 14px;
    font-weight: 600;
    line-height: 20px;
  }

  .panel-sub {
    margin-top: 2px;
    color: var(--wh-text-secondary);
    font-size: 11px;
    line-height: 16px;
  }

  .panel-badge {
    flex: 0 0 auto;
    height: 20px;
    padding: 0 8px;
    border-radius: 999px;
    font-size: 11px;
    font-weight: 600;
    line-height: 20px;
    transition: background-color 0.16s, color 0.16s;
  }
}

.theme-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;

  .theme-item {
    position: relative;
    display: flex;
    align-items: center;
    gap: 8px;
    padding: 9px;
    border: 1px solid var(--wh-border-light);
    border-radius: 12px;
    background: var(--wh-surface);
    text-align: left;
    cursor: pointer;
    transition:
      border-color var(--wh-duration) var(--wh-ease),
      background-color var(--wh-duration) var(--wh-ease),
      box-shadow var(--wh-duration) var(--wh-ease),
      transform var(--wh-duration) var(--wh-ease);

    &:hover {
      border-color: rgba(var(--wh-brand-rgb), 0.34);
      background: var(--wh-brand-soft);
      transform: translateY(-1px);
    }

    &.active {
      border-color: rgba(var(--wh-brand-rgb), 0.5);
      background: var(--wh-brand-soft);
      box-shadow: 0 0 0 3px rgba(var(--wh-brand-rgb), 0.12);
    }

    .swatch {
      width: 28px;
      height: 28px;
      flex: 0 0 28px;
      border-radius: 9px;
      box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.28), 0 2px 6px -1px rgba(24, 32, 48, 0.18);
    }

    .item-text {
      display: flex;
      flex-direction: column;
      min-width: 0;

      b {
        color: var(--wh-text);
        font-size: 13px;
        font-weight: 600;
        line-height: 17px;
      }

      i {
        color: var(--wh-text-secondary);
        font-size: 10px;
        font-style: normal;
        line-height: 14px;
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }
    }

    .tick {
      position: absolute;
      top: 6px;
      right: 6px;
      color: var(--wh-brand);
      font-size: 13px;
    }
  }
}

.panel-foot {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed var(--wh-border-light);
  color: var(--wh-text-secondary);
  font-size: 11px;
  line-height: 16px;

  .foot-dot {
    width: 6px;
    height: 6px;
    border-radius: 50%;
  }
}

.theme-pop-enter-active,
.theme-pop-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}
</style>

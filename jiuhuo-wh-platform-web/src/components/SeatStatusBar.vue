<template>
  <div class="seat-status" :class="'is-' + tone">
    <span class="seat-dot"></span>
    <div class="seat-text">
      <b>{{ stateLabel }}</b>
      <span v-if="seatReady" class="seat-sub">{{ subText }}</span>
    </div>
    <div v-if="seatReady" class="seat-actions">
      <button
        class="seat-btn"
        :disabled="busy || state === 'IDLE' || talking"
        :title="talking ? '通话中禁止切换为空闲' : '上线接听/外呼'"
        @click="change('IDLE')"
      >上线</button>
      <button
        class="seat-btn"
        :disabled="busy || talking || state === 'BREAK'"
        :title="talking ? '通话中禁止小休' : '小休（暂停派单）'"
        @click="change('BREAK')"
      >小休</button>
      <button
        class="seat-btn danger"
        :disabled="busy || talking || state === 'OFFLINE'"
        :title="talking ? '通话中禁止下线，请先挂断' : '下线'"
        @click="change('OFFLINE')"
      >下线</button>
    </div>
    <span v-else-if="loaded" class="seat-sub seat-muted">未建档坐席</span>
  </div>
</template>

<script>
import { ElMessage } from 'element-plus'
import {
  getWhSelfSeatStateAPI,
  changeWhSelfSeatStateAPI,
  heartbeatWhSeatAPI
} from '@/api/wh/seat'

/** 心跳间隔：30 秒上报一次 */
const HEARTBEAT_MS = 30000
/** 超过 90 秒没有心跳回执视为离线 */
const OFFLINE_MS = 90000

const STATE_TEXT = {
  OFFLINE: '已下线',
  IDLE: '已上线',
  RINGING: '振铃中',
  TALKING: '通话中',
  ACW: '话后处理',
  BREAK: '小休中'
}

/**
 * 坐席状态条：上线/小休/下线 + 心跳上报
 * 通话中（振铃/通话）禁止小休与下线；90 秒无心跳回执展示离线。
 */
export default {
  name: 'SeatStatusBar',
  data() {
    return {
      state: 'OFFLINE',
      seatReady: false,
      loaded: false,
      busy: false,
      lastBeatAt: 0,
      clock: Date.now(),
      heartbeatTimer: null,
      tickTimer: null
    }
  },
  computed: {
    talking() {
      return this.state === 'RINGING' || this.state === 'TALKING'
    },
    heartbeatLost() {
      return this.state !== 'OFFLINE' && this.lastBeatAt > 0 && this.clock - this.lastBeatAt > OFFLINE_MS
    },
    stateLabel() {
      if (this.heartbeatLost) return '离线（心跳超时）'
      if (!this.loaded) return '状态检测中'
      if (!this.seatReady) return '未开通坐席'
      return STATE_TEXT[this.state] || this.state || '已下线'
    },
    tone() {
      if (this.heartbeatLost || this.state === 'OFFLINE') return 'offline'
      if (this.talking) return 'busy'
      if (this.state === 'BREAK') return 'break'
      return 'online'
    },
    subText() {
      if (this.heartbeatLost) return '90 秒无心跳，请重新上线'
      if (this.state === 'OFFLINE') return '点击「上线」开始接单'
      if (this.state === 'BREAK') return '小休中不参与派单'
      if (this.talking) return '通话中不可小休/下线'
      return '心跳正常'
    }
  },
  created() {
    this.loadState()
  },
  beforeUnmount() {
    this.stopTimers()
  },
  beforeDestroy() {
    this.stopTimers()
  },
  methods: {
    async loadState() {
      try {
        const res = await getWhSelfSeatStateAPI()
        const data = (res && res.data) || {}
        this.applyState(data.state)
        this.seatReady = true
        this.lastBeatAt = Date.now()
        this.startHeartbeat()
      } catch (e) {
        // 未建坐席（4804）或接口异常：不展示操作按钮，避免误点
        this.seatReady = false
        this.state = 'OFFLINE'
      } finally {
        this.loaded = true
      }
    },
    applyState(state) {
      if (state) this.state = state
    },
    async change(target) {
      if (this.busy) return
      this.busy = true
      try {
        const res = await changeWhSelfSeatStateAPI({ state: target })
        const data = (res && res.data) || {}
        this.applyState(data.state || target)
        this.lastBeatAt = Date.now()
        if (this.state === 'OFFLINE') {
          this.stopTimers()
        } else {
          this.startHeartbeat()
        }
        if (this.state !== target) {
          ElMessage.warning(data.message || '状态未变更，请刷新后重试')
        } else {
          ElMessage.success(`已切换为${STATE_TEXT[target] || target}`)
        }
      } catch (e) {
        // 失败提示由请求拦截器统一弹出（如「通话中禁止小休或下线」），这里只回读服务端状态
        this.loadState()
      } finally {
        this.busy = false
      }
    },
    startHeartbeat() {
      this.stopTimers()
      this.tickTimer = setInterval(() => {
        this.clock = Date.now()
      }, 5000)
      if (this.state === 'OFFLINE') return
      this.heartbeatTimer = setInterval(() => this.beat(), HEARTBEAT_MS)
    },
    async beat() {
      if (this.state === 'OFFLINE') return
      try {
        const res = await heartbeatWhSeatAPI({ agentVersion: 'web' })
        const data = (res && res.data) || {}
        this.applyState(data.state)
        this.lastBeatAt = Date.now()
        this.clock = Date.now()
      } catch (e) {
        // 心跳失败保留上一次回执时间，超过 90 秒自动展示离线
      }
    },
    stopTimers() {
      if (this.heartbeatTimer) {
        clearInterval(this.heartbeatTimer)
        this.heartbeatTimer = null
      }
      if (this.tickTimer) {
        clearInterval(this.tickTimer)
        this.tickTimer = null
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.seat-status {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 8px 4px 10px;
  border: 1px solid var(--wh-border-light);
  border-radius: 999px;
  background: #fff;
  font-size: 12px;
  line-height: 16px;

  .seat-dot {
    width: 8px;
    height: 8px;
    flex: 0 0 8px;
    border-radius: 50%;
    background: #98a2b3;
  }

  &.is-online .seat-dot {
    background: #12b76a;
    box-shadow: 0 0 0 3px rgba(18, 183, 106, 0.16);
  }

  &.is-busy .seat-dot {
    background: var(--wh-brand);
    box-shadow: 0 0 0 3px rgba(var(--wh-brand-rgb), 0.16);
  }

  &.is-break .seat-dot {
    background: #f79009;
    box-shadow: 0 0 0 3px rgba(247, 144, 9, 0.16);
  }

  &.is-offline .seat-dot {
    background: #98a2b3;
  }

  .seat-text {
    display: flex;
    flex-direction: column;
    min-width: 0;

    b {
      color: var(--wh-text);
      font-size: 12px;
      font-weight: 600;
      white-space: nowrap;
    }

    .seat-sub {
      color: var(--wh-text-tertiary);
      font-size: 11px;
      white-space: nowrap;
    }
  }

  .seat-muted {
    color: var(--wh-text-tertiary);
  }

  .seat-actions {
    display: flex;
    align-items: center;
    gap: 2px;
    margin-left: 4px;
  }

  .seat-btn {
    border: none;
    background: transparent;
    color: var(--wh-brand-dark);
    font-size: 12px;
    padding: 3px 6px;
    border-radius: 999px;
    cursor: pointer;

    &:hover:not(:disabled) {
      background: var(--wh-brand-soft);
    }

    &.danger {
      color: #b42318;
    }

    &:disabled {
      color: #b9bfca;
      cursor: not-allowed;
    }
  }
}

@media (max-width: 900px) {
  .seat-status .seat-text {
    display: none;
  }
}
</style>

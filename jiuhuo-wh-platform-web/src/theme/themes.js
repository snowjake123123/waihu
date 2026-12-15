/**
 * 界面主题（全部为浅色皮肤）
 * 每套主题只描述品牌色与底色，具体 CSS 变量在 src/styles/index.scss 的
 * html[data-theme='xxx'] 块里声明，Element Plus 主色随之联动。
 * 默认皮肤为「深海」，:root 即深海配色，未设置 data-theme 时也保持一致。
 */
export const THEMES = [
  { key: 'ocean', name: '深海', desc: '商务蓝 · 默认', brand: '#2563eb', dark: '#1d4ed8', soft: '#e8f0fe', bg: '#f2f5fa' },
  { key: 'violet', name: '紫霞', desc: '品牌紫 · 经典', brand: '#5b54e8', dark: '#4a43c8', soft: '#eeecfd', bg: '#f4f5f7' },
  { key: 'jade', name: '青峦', desc: '青碧 · 清新', brand: '#0f9b8e', dark: '#0b7a70', soft: '#e4f6f3', bg: '#f2f8f6' },
  { key: 'amber', name: '暖阳', desc: '橙金 · 温暖', brand: '#d97706', dark: '#b45309', soft: '#fdf1e0', bg: '#faf6f0' },
  { key: 'rose', name: '绯樱', desc: '玫粉 · 柔和', brand: '#db2777', dark: '#be185d', soft: '#fde8f1', bg: '#faf3f6' },
  { key: 'graphite', name: '石墨', desc: '灰蓝 · 克制', brand: '#475569', dark: '#334155', soft: '#eef1f5', bg: '#f4f6f8' }
]

// 默认皮肤由紫霞换成深海后，换一个存储键，让老用户也落到新默认
const STORAGE_KEY = 'wh_theme_v2'
const DEFAULT_KEY = 'ocean'

export function getThemeKey() {
  try {
    return localStorage.getItem(STORAGE_KEY) || DEFAULT_KEY
  } catch (e) {
    return DEFAULT_KEY
  }
}

export function applyTheme(key) {
  const theme = THEMES.find(t => t.key === key) || THEMES[0]
  document.documentElement.setAttribute('data-theme', theme.key)
  try {
    localStorage.setItem(STORAGE_KEY, theme.key)
  } catch (e) {
    /* 忽略隐私模式下的存储异常 */
  }
  // 通知图表等 Canvas 渲染组件按新配色重绘（Canvas 读不到 CSS 变量）
  window.dispatchEvent(new CustomEvent('wh-theme-change', { detail: theme }))
  return theme
}

/** 首屏调用：把上次选择的皮肤挂到 html 上，避免刷新闪一下 */
export function initTheme() {
  return applyTheme(getThemeKey())
}

/**
 * 打开新版打印（久火云印）的新标签页（用户 2026-11-10）：
 * 新标签页要在点击当下打开（否则浏览器会拦），久火云印的地址要等后端签好票据才有。
 * 先打开静态加载页 public/print-loading.html（地址栏是正常地址，不是 about:blank），拿到地址后让这个页签跳过去；
 * 失败时在加载页里显示原因，不直接关掉页签。
 * ERP 前端（gavin-erp-front）、管理后台前端（jiuhuo-manager-front）的这个文件和 public/print-loading.html 各一份、内容相同，改动时两边一起改。
 */

const LOADING_PAGE = `${import.meta.env.BASE_URL}print-loading.html`

/**
 * 在点击当下打开加载页
 * @param {'preview'|'batch'|'view'|'design'} action 入口，决定加载页上的文案
 * @returns {{ blocked: boolean, go: (url: string) => void, fail: (reason?: string) => void }}
 *   blocked：浏览器拦了新标签页；go：跳到久火云印（被拦时在当前页打开）；fail：加载页显示失败原因
 */
export function openPrintTab(action) {
  const win = window.open(`${LOADING_PAGE}?action=${encodeURIComponent(action)}`, '_blank')
  return {
    blocked: !win,
    go(url) {
      // replace：在久火云印里点「后退」不会回到加载页；用户已经关掉加载页时不再打开
      if (!win) window.location.href = url
      else if (!win.closed) win.location.replace(url)
    },
    fail(reason) {
      if (!win || win.closed) return
      // 加载页可能还没加载完（qpFail 还没定义），等它一会儿
      let tries = 0
      const timer = setInterval(() => {
        tries++
        try {
          if (typeof win.qpFail === 'function') {
            clearInterval(timer)
            win.qpFail(reason)
          } else if (tries > 50) {
            clearInterval(timer)
            win.close()
          }
        } catch {
          clearInterval(timer)
        }
      }, 100)
    }
  }
}

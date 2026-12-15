import http from '@/utils/request'
import logo from '@/assets/images/logo.jpg'

// 新版打印（久火云印）：打开预置模板设计器的地址（一次性票据，5 分钟内有效）；docCode 可选，直接打开某张单据。
// systemLogo：左上角同一张 logo 的完整地址，久火云印右上角「当前系统」显示它（REV-0005：系统名称和 logo 由调用方给）
export function printV2DesignerUrl(docCode) {
  const params = { systemLogo: new URL(logo, window.location.href).href }
  if (docCode) params.docCode = docCode
  return http({
    url: '/matedata/print-v2/designer-url',
    method: 'post',
    params
  })
}

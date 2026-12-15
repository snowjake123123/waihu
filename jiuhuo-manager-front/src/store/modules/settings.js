import { getFilePreviewUrlAPI } from '@/api/file'

const useSettingsStore = defineStore(
  'settings',
  {
    state: () => ({
      title: '',
      theme: '#3481E3',
      sideTheme: 'theme-dark',
      tagsView: true,
      fixedHeader: true,
      sidebarLogo: true,
      dynamicTitle: true,
      filePreviewUrl: '',
    }),
    actions: {
      // 修改布局设置
      changeSetting(data) {
        const { key, value } = data
        if (this.hasOwnProperty(key)) {
          this[key] = value
        }
      },
      // 设置文件预览地址
      filePreviewUrlSetting() {
        getFilePreviewUrlAPI().then(res => {
          this.filePreviewUrl = res.data || ''
        }).catch()
      }
    }
  })

export default useSettingsStore

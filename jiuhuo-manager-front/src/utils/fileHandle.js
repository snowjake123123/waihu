export class FileHandle {
  constructor(fileList = [], addList = [], delList = [], updateList = [], updateFileList = []) {
    this.fileList = fileList
    this.addList = addList
    this.delList = delList
    this.updateList = updateList
    this.updateFileList = updateFileList
  }
  // 获取原始数据
  setFileData(data, type = '', alias = 'objType', num = -1) {
    this.fileList = data || []
    type = type.toString()
    if (type) {
      return this.filterFile(type, alias, num)
    }
    return this.fileList
  }
  // 过滤数据
  filterFile(type, alias, num) {
    let list = this.fileList.filter(item => item[alias] === type)
    if (list.length > 0 && num > -1) {
      list = list.slice(-num)
    }
    return list
  }
  // 删除id集合
  delFile(data) {
    if (!data[0] || data.length === 0) {
      return
    }
    data.forEach(item => {
      if (item.id) {
        this.delList.push(item.id)
      } else {
        const index = this.addList.findIndex(r => JSON.stringify(r) === JSON.stringify(item))
        if (index !== -1) {
          this.addList.splice(index, 1)
        }
      }
    })
    this.delList = [...new Set(this.delList)]
  }
  // 新增集合
  setAddFile(data) {
    if (!data[0] || data.length === 0) {
      return
    }
    this.addList = [...this.addList, ...data].filter(item => item.fileId)
  }
  // 组装数据传参
  getFileData(data) {
    if (this.updateList.length > 0) {
      this.getUpdateFile()
    }
    return {
      fileList: this.addList,
      deleteIdList: this.delList,
      updateFileList: this.updateFileList,
      ...data
    }
  }
  // 预处理修改外名称
  updateFile(objId, name, bizType = null) {
    this.updateList.forEach(item => {
      if (item.bizType === bizType) {
        item.objFileName = name
      }
    })
    const state = this.updateList.some(item => item.bizType === bizType)
    if (!state) {
      this.updateList.push({ objId, objFileName: name, bizType })
    }
  }
  // 组装修改外部名称集合
  getUpdateFile() {
    this.updateFileList = []
    this.updateList.forEach(i => {
      if (i.objId) {
        this.fileList.forEach(r => {
          this.updateFileList.push({
            ...r,
            objFileName: i.objFileName
          })
        })
      } else {
        this.addList.forEach(r => {
          this.updateFileList.push({
            ...r,
            objFileName: i.objFileName
          })
        })
      }
    })
  }
  // 设置主图
  setUpdateFile(data) {
    this.updateFileList = data
  }
  // 重置
  resetFile() {
    this.fileList = []
    this.addList = []
    this.delList = []
    this.updateList = []
    this.updateFileList = []
  }
}


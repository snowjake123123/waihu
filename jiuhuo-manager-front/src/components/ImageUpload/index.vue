<template>
  <div class="component-upload-image">
    <!-- .jpg,.jpeg,.png,.gif,.bmp,.pdf,.JPG,.JPEG,.PBG,.GIF,.BMP,.PDF -->
    <el-upload
      multiple
      :action="uploadImgUrl"
      :accept="getFileTypeSuggest(fileType)"
      list-type="picture-card"
      :on-remove="handleRemove"
      :on-success="handleUploadSuccess"
      :before-upload="handleBeforeUpload"
      :http-request="uploadOss"
      :limit="limit"
      :on-error="handleUploadError"
      :on-exceed="handleExceed"
      ref="imageUpload"
      name="file"
      :before-remove="handleDelete"
      :show-file-list="true"
      :headers="headers"
      :disabled="disabledUpload"
      v-model:file-list="fileList"
      :on-preview="handlePictureCardPreview"
      :class="{ hide: fileList.length >= limit }"
      :auto-upload="autoUpload"
    >
      <el-icon class="avatar-uploader-icon"><plus /></el-icon>
      <div v-if="showTip" class="el-upload__tip" style="display: table-row;position: absolute;bottom: 20px;">
        <span class="mt10">请上传大小不超过</span>
        <span v-if="fileSize" style="color: #f56c6c">{{ fileSize }}</span>
        <span>MB,格式为</span>
        <span v-if="fileType" style="color: #f56c6c">{{ fileType.join("/") }}</span>
        <span>的文件</span>
      </div>
      <div v-if="title" class="el-upload__tip" style="text-align:center;color:#000;margin-top: 20px">{{ props.title }}</div>
    </el-upload>
    <!-- 上传提示 -->
    

    <el-dialog
      v-model="dialogVisible"
      title="预览"
      width="800px"
      append-to-body
    >
      <img
        :src="dialogImageUrl"
        style="display: block; max-width: 100%; margin: 0 auto"
      />
    </el-dialog>
  </div>
</template>

<script setup>
import { getToken } from "@/utils/auth";
import { ref, reactive, nextTick } from 'vue'
import { handleUploadFlie, getFileTypeSuggest } from '@/utils/fileUpload'

const props = defineProps({
  modelValue: [String, Object, Array],
  // 图片数量限制
  limit: {
    type: Number,
    default: 5,
  },
  // 大小限制(MB)
  fileSize: {
    type: Number,
    default: 5,
  },
  // 文件类型, 例如['png', 'jpg', 'jpeg']
  fileType: {
    type: Array,
    default: () => ['png', 'jpg', 'jpeg', 'gif', 'bmp'],
  },
  // 上传标题
  title: {
    type: String,
    default: ''
  },
  // 是否显示提示
  isShowTip: {
    type: Boolean,
    default: true
  },
  // 是否自动上传 
  autoUpload: {
    type: Boolean,
    default: true
  },
  disabledUpload: {
    type: Boolean,
    default: false
  },
  data: {
    type: Object,
    default: function() {
      return {}
    },
  },
  // 假删除  刷新页面还显示
  isDel: {
    type: Boolean,
    default: false
  },
});

const { proxy } = getCurrentInstance();
const emit = defineEmits(['setFileId', 'update:modelValue', 'getDelFiledId'])
const number = ref(0);
const uploadList = ref([]);
const dialogImageUrl = ref("");
const dialogVisible = ref(false);
const baseUrl = import.meta.env.VITE_APP_BASE_API;
const uploadImgUrl = ref(import.meta.env.VITE_APP_BASE_API + "/common/upload"); // 上传的图片服务器地址
const headers = ref({ Authorization: "Bearer " + getToken() });
const fileList = ref([]);
const showTip = computed(
  () => props.isShowTip && (props.fileType || props.fileSize)
);

watch(() => props.modelValue, val => {
  if (val) {
    // 首先将值转为数组
    // const list = Array.isArray(val) ? val : val.split(",");
    if (val instanceof Array || val instanceof Object) {
      const list = Array.isArray(val) ? val : [val];
      // 然后将数组转为对象数组
      fileList.value = list.map(item => {
        // if (typeof item === "string") {
        // if (item.indexOf(baseUrl) === -1) {
        // item = { name: baseUrl + item, url: baseUrl + item };
        // } else {
        // }
        // }
        return { name: item.fileRealName, url: item.filePath, fileId: item.fileId, id: item.id, response: item }
      })
    }
  }
}, { deep: true, immediate: true });


// 上传到oss
async function uploadOss(params) {
  const files = [params.file]
  const fileInfo = await handleUploadFlie(files, props.data.objType, props.data['extension.bizType'] || '', props.data.tenantId || '')
  let obj = {}
  if (fileInfo.length > 0) {
    obj = {
      ...fileInfo[0],
      code: 200
    }
  } else {
    obj = {
      code: 500,
      msg: '上传失败！'
    }
  }
  return obj
}

function change(file, list) {
  fileList.value = []
  let isImg = false;
  if (props.fileType.length) {
    let fileExtension = "";
    if (file.name.lastIndexOf(".") > -1) {
      fileExtension = file.name.slice(file.name.lastIndexOf(".") + 1);
    }
    isImg = props.fileType.some(type => {
      if (file.raw.type.indexOf(type) > -1) return true;
      if (fileExtension && fileExtension.indexOf(type) > -1) return true;
      fileList.value = []
      return false;
    });
  } else {
    isImg = file.raw.type.indexOf("image") > -1;
  }
  if (!isImg) {
    proxy.$modal.msgWarning(
      `文件格式不正确, 请上传${props.fileType.join("/")}图片格式文件!`
    );
    fileList.value = []
    return false;
  }
  if (props.fileSize) {
    const isLt = file.size / 1024 / 1024 < props.fileSize;
    if (!isLt) {
      proxy.$modal.msgWarning(`上传图片大小不能超过 ${props.fileSize} MB!`);
      fileList.value = []
      return false;
    }
  }
  if(!props.autoUpload) {
    file.raw.url = list[0].url
    emit("update:modelValue", [file.raw]);
  }
}
// 上传前loading加载
function handleBeforeUpload(file) {
  let isImg = false;
  if (props.fileType.length) {
    let fileExtension = "";
    if (file.name.lastIndexOf(".") > -1) {
      fileExtension = file.name.slice(file.name.lastIndexOf(".") + 1);
    }
    isImg = props.fileType.some(type => {
      if (file.type.indexOf(type) > -1) return true;
      if (fileExtension && fileExtension.indexOf(type) > -1) return true;
      return false;
    });
  } else {
    isImg = file.type.indexOf("image") > -1;
  }
  if (!isImg) {
    proxy.$modal.msgWarning(
      `文件格式不正确, 请上传${props.fileType.join("/")}图片格式文件!`
    );
    return false;
  }
  if (props.fileSize) {
    const isLt = file.size / 1024 / 1024 < props.fileSize;
    if (!isLt) {
      proxy.$modal.msgWarning(`上传图片大小不能超过 ${props.fileSize} MB!`);
      return false;
    }
  }
  proxy.$modal.loading("正在上传图片，请稍候...");
  number.value++;
}

// 文件个数超出
function handleExceed() {
  proxy.$modal.msgWarning(`上传文件数量不能超过 ${props.limit} 个!`);
}

// 上传成功回调
function handleUploadSuccess(res, file) {
  if (res.code === 200) {
    uploadList.value.push({ name: res.fileName, url: res.fileName });
    // uploadedSuccessfully();
    proxy.$modal.closeLoading()
    const fileObj = {
      ...file.response,
      bizType: props.data['extension.bizType']
    }
    emit('setFileId', res.fileId, res.filePath, fileObj)
  } else {
    number.value--;
    proxy.$modal.closeLoading();
    proxy.$modal.msgError(res.msg);
    proxy.$refs.imageUpload.handleRemove(file);
    uploadedSuccessfully();
  }
}

// 删除
function handleRemove(file) {
  if (props.isDel) {
    emit('setFileId', '', '')
  } else {
    const fileId = file.response !== undefined ? file.response.fileId : file.fileId
    let fileObj = file.response !== undefined ? file.response : file
    fileObj = {
      ...fileObj,
      bizType: props.data['extension.bizType']
    }
    if (fileId) {
      emit('getDelFiledId', fileId, fileObj)
    }
  }
}

// 删除图片
function handleDelete() {
  // const findex = fileList.value.map(f => f.name).indexOf(file.name);
  // if (findex > -1 && uploadList.value.length === number.value) {
  //   fileList.value.splice(findex, 1);
  //   emit("update:modelValue", listToString(fileList.value));
  //   return false;
  // }
}

// 上传结束处理
function uploadedSuccessfully() {
  if (number.value > 0 && uploadList.value.length === number.value) {
    fileList.value = fileList.value.filter(f => f.url !== undefined).concat(uploadList.value);
    uploadList.value = [];
    number.value = 0;
    emit("update:modelValue", listToString(fileList.value));
    proxy.$modal.closeLoading();
  }
}

// 上传失败
function handleUploadError() {
  proxy.$modal.msgError("上传图片失败");
  proxy.$modal.closeLoading();
}

// 预览
function handlePictureCardPreview(file) {
  dialogImageUrl.value = file.url;
  dialogVisible.value = true;
}

// 对象转成指定字符串分隔
function listToString(list, separator) {
  let strs = "";
  separator = separator || ",";
  for (let i in list) {
    if (undefined !== list[i].url && list[i].url.indexOf("blob:") !== 0) {
      strs += list[i].url.replace(baseUrl, "") + separator;
    }
  }
  return strs != "" ? strs.substr(0, strs.length - 1) : "";
}
</script>

<style scoped lang="scss">
// .el-upload--picture-card 控制加号部分
:deep(.hide .el-upload--picture-card) {
    display: none;
}
:deep(.el-upload--picture-card){
  display: block;
}
.el-upload__tip{
  line-height: 1.5;
  padding: 0 5px;
}
.el-upload--picture-card i{
  display: block;
  margin: 30px auto 0;
}
</style>
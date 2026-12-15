/* eslint-disable */
import { hiprint } from './hiprint'

// 自定义设计元素
const bProviderModule = function (ops) {
  var addElementTypes = function (context) {
    context.removePrintElementTypes("bProviderModule");
    context.addPrintElementTypes(
      "bProviderModule",
      [
        new hiprint.PrintElementTypeGroup('基础', [
          {
            tid: 'bProviderModule.defaultText', title: '文本', type: 'text',
            options: {
              field: '',
              testData: '',
              fontWeight: 500,
              fontSize: 7,
              height: 7,
              textContentVerticalAlign: 'middle'
            }
          },
          {
            tid: 'bProviderModule.longText', title: '长文本', type: 'longText',
            options: {
              field: '',
              width: 200,
              fontSize: 7,
              testData: ''
            },
          },
          {
            tid: 'bProviderModule.defaultImage', title: '图片', type: 'image',
            options: {
              field: '',
              width: 50,
              height: 50
            }
          },
          {
            tid: 'bProviderModule.defaultBarcode', title: '条形码', type: 'text',
            options: {
              field: '',
              testData: '',
              height: 16,
              fontSize: 10.5,
              fontWeight: "500",
              textAlign: "center",
              textContentVerticalAlign: "middle",
              textType: "barcode"
            }
          },
          {
            tid: 'bProviderModule.defaultQrcode', title: '二维码', type: 'text',
            options: {
              field: '',
              testData: '',
              width: 32,
              height: 32,
              textType: "qrcode"
            }
          }
        ]),
        new hiprint.PrintElementTypeGroup("表格", [
          {
            tid: 'bProviderModule.table', title: '表格',
            type: 'table',
            options: {
              field: '',
              fontSize: 7
            },
            columnDisplayEditable: true,//列显示是否能编辑
            columnDisplayIndexEditable: true,//列顺序显示是否能编辑
            columnTitleEditable: true,//列标题是否能编辑
            columnResizable: true, //列宽是否能调整
            columnAlignEditable: true,//列对齐是否调整
            isEnableEditField: true, //编辑字段
            isEnableContextMenu: true, //开启右键菜单 默认true
            isEnableInsertRow: true, //插入行
            isEnableDeleteRow: true, //删除行
            isEnableInsertColumn: true, //插入列
            isEnableDeleteColumn: true, //删除列
            isEnableMergeCell: true, //合并单元格
            columns: [
              [
                {},
                {},
                {}
              ]
            ]
          }
        ]),
        // new hiprint.PrintElementTypeGroup("行业", [
        //   {
        //     tid: 'bProviderModule.header', title: '单据表头', data: '单据表头', type: 'text',
        //     options: {
        //       testData: '单据表头',
        //       height: 17,
        //       fontSize: 16.5,
        //       fontWeight: "700",
        //       textAlign: "center",
        //       hideTitle: true
        //     }
        //   },
        //   {
        //     tid: 'bProviderModule.type', title: '单据类型', data: '单据类型', type: 'text',
        //     options: {
        //       testData: '单据类型',
        //       height: 16,
        //       fontSize: 15,
        //       fontWeight: "700",
        //       textAlign: "center",
        //       hideTitle: true
        //     }
        //   },
        //   {
        //     tid: 'bProviderModule.order', title: '订单编号', data: 'XS888888888', type: 'text',
        //     options: {
        //       field: '',
        //       testData: 'XS888888888',
        //       height: 16,
        //       fontSize: 6.75,
        //       fontWeight: "700",
        //       textAlign: "left",
        //       textContentVerticalAlign: "middle"
        //     }
        //   },
        //   {
        //     tid: 'bProviderModule.date', title: '业务日期', data: '2020-01-01', type: 'text',
        //     options: {
        //       field: '',
        //       testData: '2020-01-01',
        //       height: 16,
        //       fontSize: 6.75,
        //       fontWeight: "700",
        //       textAlign: "left",
        //       textContentVerticalAlign: "middle"
        //     }
        //   }
        // ]),
        // new hiprint.PrintElementTypeGroup("客户", [
        //   {
        //     tid: 'bProviderModule.khname', title: '客户名称', data: '高级客户', type: 'text',
        //     options: {
        //       field: '',
        //       testData: '高级客户',
        //       height: 16,
        //       fontSize: 6.75,
        //       fontWeight: "700",
        //       textAlign: "left",
        //       textContentVerticalAlign: "middle"
        //     }
        //   },
        //   {
        //     tid: 'bProviderModule.tel', title: '客户电话', data: '18888888888', type: 'text',
        //     options: {
        //       field: '',
        //       testData: '18888888888',
        //       height: 16,
        //       fontSize: 6.75,
        //       fontWeight: "700",
        //       textAlign: "left",
        //       textContentVerticalAlign: "middle"
        //     }
        //   },
        // ]),
        new hiprint.PrintElementTypeGroup("辅助", [
          {
            tid: 'bProviderModule.hline',
            title: '横线',
            type: 'hline'
          },
          {
            tid: 'bProviderModule.vline',
            title: '竖线',
            type: 'vline'
          },
          {
            tid: 'bProviderModule.rect',
            title: '矩形',
            type: 'rect'
          },
          {
            tid: 'bProviderModule.oval',
            title: '椭圆',
            type: 'oval'
          }
        ])
      ]
    );
  };
  return {
    addElementTypes: addElementTypes
  };
}

export default {
  f: bProviderModule()
}

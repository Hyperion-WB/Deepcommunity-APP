// Original storefront specializations. Fixed IDs and rule values are save data.
export const ROUTE_PROFILES=Object.freeze([
  {id:'salvage',title:'拆检回收',kicker:'拆还是卖，先算零件账',summary:'接收旧机械，选择快拆换料或精分出货。商会收成品，修理铺收备件。',machine:'分拣台',buyer:'联轨工长 · 温葵',faction:'guild',upgrade:'双层分拣架',offer:[
    ['brass-rail','roller-cage',37,34],['paddle-gasket','brass-rail',34,41],['roller-cage','paddle-gasket',35,33],
  ]},
  {id:'water',title:'水务巡检',kicker:'别把盲修当验收',summary:'检测一台旧水务设备，判断能否直接校验、是否要补校；交付轮值验收合同。',machine:'水务检验台',buyer:'外堤巡检 · 蔡原',faction:'outpost',upgrade:'并联校验座',offer:[
    ['tea-kettle','valve-dial',41,46],['valve-dial','tea-kettle',44,46],['tea-kettle','valve-dial',43,48],
  ]},
  {id:'consign',title:'原貌寄售',kicker:'不是所有旧物都值得修',summary:'不改货、不用机器。保留原貌、占着展示位等收藏人；也可低价把本钱先收回来。',machine:null,buyer:'档房收货 · 尹苗',faction:'locals',upgrade:'专用预约簿',offer:[
    ['brass-token','quiet-film',43,62],['ticket-fold','brass-token',52,45],['quiet-film','ticket-fold',63,55],
  ]},
]);

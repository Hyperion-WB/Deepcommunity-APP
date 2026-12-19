// Expansion content only. Existing authored days, stock IDs and save signatures stay unchanged.
// Unlike regular shop offers, these suppliers appear only after choosing to visit a district.
const offer=(id,item,supplier,ask,note,faction)=>Object.freeze({
  id,itemId:'stock-'+item,supplier,ask,note,...(faction?{faction}:{}),
});
const stop=(id,name,description,day,cost,offers)=>Object.freeze({
  id,name,description,day,cost,offers:Object.freeze(offers),
});
const branch=(id,name,description,day,cost,rent,capacity,wants,base,buyer)=>Object.freeze({
  id,name,description,day,cost,rent,capacity,wants:Object.freeze(wants),base,buyer,
});
const recipe=(id,name,description,day,parts,cost,inputs,output)=>Object.freeze({
  id,name,description,day,parts,cost,inputs:Object.freeze(inputs.map(x=>'stock-'+x)),output:'stock-'+output,
});
const item=(id,name,art,category,base,description,condition,clues)=>Object.freeze({
  id:'stock-'+id,name,art,category,base,description,condition,provenance:'uncertain',
  clues:Object.freeze(clues.map(([id,label,detail])=>Object.freeze({id,label,detail,discount:0}))),
});

export const NETWORK_STOPS=Object.freeze([
  stop('rail-yard','旧轨检修棚','小咸在拆移修台。这里最容易碰到滚轮、导轨和胶条，价低，但来路仍得逐件核对。',2,9,[
    offer('rail-cage','roller-cage','小咸 · 摊开的工具布',31,'师傅把配对座都留在台面；想组走轨托架，最好连导轨一起看。','guild'),
    offer('rail-rails','brass-rail','阿契 · 退料清单第二栏',39,'两只轨座要成对用；弯口可以导正，不必磨掉旧漆。','guild'),
    offer('rail-gasket','paddle-gasket','雍宁 · 练习板余料',30,'右条偏硬；隔雨架只用其中一条，另一条可以留作练手。','guild'),
  ]),
  stop('ferry-steps','渡口旧器台','最后一班开走，闻禾把用旧的候车设备放上长凳。买器物不等于替她续掉原来的服务合同。',3,11,[
    offer('ferry-lamp','cushion-lamp','闻禾 · 候车室退下的小灯',49,'罩缘不对称是有意的；先核施工签收联。','locals'),
    offer('ferry-warmer','seat-warmer','汀阿姨 · 暖脚垫余件',38,'不要求通宵供热；短途联接件不需要改高档。','locals'),
    offer('ferry-blanket','blanket-box','林迟 · 轮渡壳和原绒衬',55,'若没有两份归还署，别把薄匣和内衬当成都能转卖。','locals'),
  ]),
  stop('print-alley','纸档后巷','夜校和档房会轮流在檐下抄旧单。能转让的是器物，写在单上的人名不是。',5,13,[
    offer('print-fold','folding-docket','秋阑 · 晒干的雨印回条',45,'允许归档，不等于附带原托管货；原来的湿印也未必该擦。','outpost'),
    offer('print-token','brass-token','秦白 · 撤架的两色候牌',41,'号码已离开服务；原来的漆对等候秩序仍有解释价值。','outpost'),
    offer('print-ticket','ticket-fold','徐白 · 旧册压纸条',52,'只售离岗旧册；不要为新抄的漂亮一页抹掉涂改原件。','outpost'),
  ]),
  stop('high-bazaar','上层换物桥','桥上的三方摊主同时开门。有人卖完成就能上的货，也有人把不能转售的借物混着拿来试价。',8,16,[
    offer('high-counter','safety-counter','秦白 · 号牌架退台',64,'光格有缺也能用；当样机或展示件交易更合适。','locals'),
    offer('high-quiet','quiet-film','徐白 · 低声翻放映卷',68,'复制比原件清，但别把那一秒静音填满。','outpost'),
    offer('high-route','route-glass','过桥货手 · 无右签',48,'递来的是旧号，不是出库权。即使价格好看也建议先查清。'),
    offer('high-frog','fizz-frog','老鲲 · 三眼小蛙',54,'第三口冒不出泡，别当后厨食用器材。','locals'),
  ]),
]);

export const NETWORK_BRANCHES=Object.freeze([
  branch('dock-kiosk','渡口寄售窗','面向夜班旅客，旧器和新奇小物转得快；柜小，档案不接。夜间关窗前收租。',4,75,4,2,
    ['utility','novelty'],112,'汀阿姨 · 渡口寄售窗'),
  branch('shift-depot','巡检合作柜','巡检班收档案、零件和合成器材；来路清楚的货在这里更好卖。但租高，日用品不接。',8,135,7,3,
    ['archive','parts'],125,'雍宁 · 巡检合作柜'),
]);

export const NETWORK_ITEMS=Object.freeze([
  item('mended-guide','对位走轨托架','battery','parts',114,'原轨座校正后与带扣滚轮托对位。旧漆仍辨方向，不把练习件当现役运输保障。','一级整备 · 双导位可动',[
    ['track','试空推对位','八指以内能顺滑导回；额外承载没有做过证明。'],
    ['ledger','核组装号','签的是两件旧材及其生产记录，不能单凭装好就证明旧材归属。'],
  ]),
  item('ferry-hearth','候车低光暖座模组','beacon','utility',146,'不照着面孔、不追着人走。小灯照空座，脚垫只在低档接电。','一级整备 · 窗侧可调暗',[
    ['screen','试遮光片','暖垫和灯可分档使用；宣传牌应写低光，不能冒称应急照明。'],
    ['ledger','核拆件来源','两份原处置说明应随组装单存留；这不是重写来路的一张新证。'],
  ]),
  item('rain-parcel','檐下巡检转运架','tin','parts',210,'对位托架外添两道隔雨边，递收据的人不必把整叠纸带出檐口。','二级整备 · 雨侧留槽',[
    ['rain','试导雨边','只让纸签脱离直滴；不能把样架充作严密封存柜。'],
    ['ledger','核分层来料','保留托架批次和新胶条号，也不涂掉旧构件的原产权。'],
  ]),
  item('quiet-await','静夜乘客服务箱','beacon','utility',235,'低光模组与两片匣盖合壳，留出轮候的人可自己调亮的一面。','二级整备 · 留温不加热',[
    ['switch','试冷机开关','关灯不会切掉未来的领用登记，这些零件原本就不含名单。'],
    ['ledger','核模组和外匣','领取到的是新装的一箱旧物，不自动获得原设施运营资格。'],
  ]),
  item('evidence-board','双面空号凭据架','logbook','archive',152,'雨印回条与旧号牌一起装入可翻夹。只指示纸张次序，不让旧号码指认活人。','一级整备 · 双面可翻',[
    ['edge','比对两面标法','一面从窗口开始数；另一面按折缝排，数字故意不对应姓名。'],
    ['ledger','核留档权限','只保留物件和可展示的旧联；有争议的来料仍得单列。'],
  ]),
]);

export const NETWORK_RECIPES=Object.freeze([
  recipe('guide-assembly','组装对位走轨托架','滚轮托和青铜导轨成对校准。可在巡检合作柜售，也可留给下一班的转运架。',3,1,12,
    ['roller-cage','brass-rail'],'mended-guide'),
  recipe('hearth-assembly','组装候车低光暖座','将隔窗小灯与脚垫的低档接点做成可分的展示模组。留到第二级还能搭进保温匣。',4,1,15,
    ['cushion-lamp','seat-warmer'],'ferry-hearth'),
  recipe('rain-assembly','装配檐下巡检转运架','用已装好的走轨托架扣住旧胶条。把一级半成品销售还是二次加工，是两种出货节奏。',6,1,19,
    ['mended-guide','paddle-gasket'],'rain-parcel'),
  recipe('await-assembly','封装静夜乘客服务箱','把低光模组装进现有保温匣，不换掉绒衬和旧匣原号。',7,2,23,
    ['ferry-hearth','blanket-box'],'quiet-await'),
  recipe('archive-assembly','合装双面空号凭据架','保留湿印与漆差，将单据和号牌独立夹紧。检查归档权限不能省略。',5,1,13,
    ['folding-docket','brass-token'],'evidence-board'),
]);

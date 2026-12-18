// Original side dispatches. No external services, real payments, clocks or untrusted effects.
// Eligibility and consequences are interpreted by the shop engine, never by these strings.
const deepFreeze = x => {
  if (x && typeof x === 'object') {
    Object.values(x).forEach(deepFreeze);
    Object.freeze(x);
  }
  return x;
};
const job = (slug,title,brief,duration,every,offset,requires,reward,expired,ending)=>{
  return {id:'contract-'+slug,title,brief,duration,every,offset,requires,reward,expired,ending};
};
const offer = (id,label,detail,effect)=>({id,label,detail,effect});
const event = (slug,title,brief,every,offset,choices,requires={})=>{
  return {id:'supply-'+slug,title,brief,every,offset,requires,choices};
};

export const SHOP_JOBS = deepFreeze([
  job('wet-shift-light','晚班门厅补灯','互助柜的灯昨晚没回来。附近两班就共用这一道门厅，阿辙想借一件能归还的日用品，不要典藏。',2,3,0,
    {category:'utility'},{cash:62,faction:'locals',standing:1},{faction:'locals',standing:-1},
    '阿辙把去向栏贴在门厅墙角。回来的人知道灯用完后往哪放。'),
  job('dry-locker','防潮柜公用件','洪班要用锁柜，先排查夹扣；交普通备件即可。送去瞎配的材料反而会耽误下班。',2,4,0,
    {category:'parts',evidence:'clear'},{cash:75,parts:1,faction:'locals',standing:1},{faction:'locals',standing:-1},
    '柜门底只挂了两只钥匙位，下班的人不用拿自己的备用钥来凑数。'),
  job('borrowed-shadows','夜校柜台演示','夜校公开课还缺一样可以拿起来比的东西。用途说不准也可以写“不详”，不拿猜测当资格。',3,4,1,
    {category:'novelty'},{cash:71,faction:'locals',standing:1},{faction:'locals',standing:-1},
    '讲师在学生意见旁加了一个空白栏，给下一位还没想好的同学。'),
  job('reused-stock','修好的公用工具','轮值桌只买能继续用的普通器具。记录拆换位置，不用把反复修过的历史擦掉。',3,5,0,
    {category:'utility',repaired:true},{cash:93,parts:1,faction:'locals',standing:1},{faction:'locals',standing:-1},
    '借用标签上清清楚楚写着哪些地方修过。有人动手前，先用手摸了一下旧接缝。'),
  job('plural-sign','借件不问名','街坊希望有人借得到旧摆件，暂时不必把原主姓名补完整。旧物说明得留一句“来源待核”。',2,5,2,
    {category:'novelty',evidence:'missing'},{cash:66,parts:1,faction:'locals',standing:1},{faction:'locals',standing:-1},
    '柜面只出现一枚新编号，没把没认出来的人猜成同一个熟客。'),
  job('paired-sleeve','短尺拼箱','商网不再看外包装上写的型号，只找可以摊开核对的零件。物品最低状况和来路比花纹重要。',2,3,1,
    {category:'parts'},{cash:77,faction:'guild',standing:1},{faction:'guild',standing:-1},
    '对接人将货箱改为两小格，取用补件时不必每次把另一层也掀开。'),
  job('spare-mould','旧模补样','第三批样件形状不齐，有补过的零件反而能拿来比较。要能指出补缝的位置，包装别提量产。',3,5,1,
    {category:'parts',repaired:true},{cash:102,parts:1,faction:'guild',standing:1},{faction:'guild',standing:-1},
    '样件放进匣子时朝上露着一条修好的缝，下一班就照这个位置摸。'),
  job('split-stamp','只收校准样','商网希望押后一个新样订单。你交一件经过完整核查的日用品，就能让他们先检查本批搭扣。',2,5,3,
    {category:'utility',evidence:'clear',reputation:{faction:'guild',atLeast:1}},{cash:89,parts:2,faction:'guild',standing:2},{faction:'guild',standing:-1},
    '他们把试装规则盖在外套纸上。另一只手拿的笔，终于不用再给每个抽屉估一次。'),
  job('honest-cost','拆包对账','商网愿接一件状态尚不完整的部件，按“缺记录部件”走备料，不得标成测试通过。',2,4,3,
    {category:'parts',evidence:'missing'},{cash:73,parts:1,faction:'guild',standing:1},{faction:'guild',standing:-1},
    '收件单没让你补签已经核实。两位手艺人的样品还可以分别再送一轮。'),
  job('verified-sample','旧档展示角','档案站要借可公开的旧档一件。旧标签不够就等等，不需要拿更多未查物件去凑一套。',3,3,2,
    {category:'archive',evidence:'clear'},{cash:94,faction:'outpost',standing:1},{faction:'outpost',standing:-1},
    '说明纸没盖谁做错，只留了来历可查看的方式。值守员亲自把它读完再上架。'),
  job('sealed-witness','待核封袋','接收处可以把有争议的旧档单独封存。帮助他们保存就好，不让交付动作自动变成真实性背书。',2,4,2,
    {category:'archive',evidence:'disputed'},{cash:72,parts:1,faction:'outpost',standing:1},{faction:'outpost',standing:-1},
    '封袋贴有“已有异议”，不靠火漆厚度分出哪一边是真的。'),
  job('small-reference','不完整的也能留','档案站的旧物支持分批留记录。交来路记录暂缺、但类别明确的档件，用作对照位；只标未知。',3,5,4,
    {category:'archive',evidence:'missing'},{cash:82,faction:'outpost',standing:1},{faction:'outpost',standing:-1},
    '领件人把未完成的日期格留空，没有从前一件抄一个看起来很像的。'),
  job('before-close','手作节临时替位','展示页在两天后换刊。现场少一件可摸的原样物，不求精致，不同意把没有出处的名字写成卖点。',2,3,2,
    {category:'novelty',evidence:'clear'},{cash:87,faction:'locals',standing:1},{faction:'locals',standing:-1},
    '展牌打出一张薄的临时版，等到下一次有机会补齐贡献记号。'),
  job('light-in-blank','公共说明样件','站方想示范旧器件没有背书时该怎么标。送一件有争议的日用品，不运行，不用它替换真正的现场器材。',3,4,1,
    {category:'utility',evidence:'disputed'},{cash:78,parts:1,faction:'outpost',standing:1},{faction:'outpost',standing:-1},
    '说明柜把“情况不明”写到第一行。拿来做比较的人不会把指示灯当成凭证。'),
  job('jig-and-note','在样件边写两次','给借件室一件已经修整且来历确认的日用品。不同经手人都可以认领自己写下的补记。',3,5,3,
    {category:'utility',evidence:'clear',repaired:true,reputation:{faction:'outpost',atLeast:1}},
    {cash:111,parts:2,faction:'outpost',standing:2},{faction:'outpost',standing:-1},
    '两张补记并排放着，中间没有一张改口的重印件。'),
  job('untagged-exhibit','匿名手作月','陈列志愿组想接一个有争议但可以匿名展示的手作摆件。不是商品认证，拒绝为它猜测作者。',2,5,4,
    {category:'novelty',evidence:'disputed'},{cash:67,parts:1,faction:'locals',standing:1},{faction:'locals',standing:-1},
    '互助柜换了新的空白纸签，故事可以由原来的人自己来补。'),
]);

export const SHOP_EVENTS = deepFreeze([
  event('rain-sheet','雨布临时采购','邻柜可以带一小卷旧防潮布。要现在分摊工钱，或让这卷布先供别人用。',4,0,[
    offer('buy','分摊工钱','付十八营业币，领两份修补料。',{cash:-18,parts:2}),
    offer('defer','让给邻柜','不支出也不领料。',{}),
  ]),
  event('closed-shelf','仓架暂停一格','脚架卡住，暂时在账房挂一张临时提醒。你可自费整备，或排进例行修理。',5,1,[
    offer('mend','付费安全整备','付十四营业币，档案站好感加一，登记检查风险减一。',{cash:-14,faction:'outpost',standing:1,auditRisk:-1}),
    offer('note','挂暂停牌','不支出，不背书，也不影响现有物件。',{}),
  ]),
  event('sample-strip','样条靠边放','供货人愿意把三条余料合在一个包里，手工取料价更便宜，但今晚就要确定是否领。',5,2,[
    offer('bundle','收一包余料','二十四营业币换三份修补料。',{cash:-24,parts:3}),
    offer('defer','不预付','不领料，不欠账。',{}),
  ]),
  event('gate-scrap','告示夹掉下来','公议站的纸夹缺半截，不涉及任何有效判定。手上有一份余料才可支援。',4,1,[
    offer('fit','支出余料修夹','花一份修补料；报销十二营业币，街坊好感加一。',{cash:12,parts:-1,faction:'locals',standing:1}),
    offer('leave','留待下次停工','没有报销或立场变化。',{}),
  ]),
  event('public-screw','柜底有错批件','互助柜把包装混了，愿意用一份料换两张完整对照标。',5,3,[
    offer('relable','帮忙校对标签','支出一份修补料，获九营业币，档案站好感加一，登记检查风险减一。',{cash:9,parts:-1,faction:'outpost',standing:1,auditRisk:-1}),
    offer('pass','请原经手人核对','不领料、不支出。',{}),
  ]),
  event('paper-delivery','一趟没有卡时的货车','供货商能顺手捎一批安全的小件用料，但不保证下次在同条线经过。',3,1,[
    offer('pick','付运费领料','十营业币领一份修补料。',{cash:-10,parts:1}),
    offer('skip','保持旧计划','等原来的供货途径，不作收费。',{}),
  ]),
  event('shift-board','重新挂库位标线','商网为夜间交接做临时标线，愿意报销一点材料。已经挂好的牌不会被重新扣件。',5,4,[
    offer('assign','腾一份料改挂','用一份修补料，领十五营业币，商网好感加一。',{cash:15,parts:-1,faction:'guild',standing:1}),
    offer('queue','等白班排期','不改变现金与存料。',{}),
  ]),
  event('different-number','同一卷贴错标签','现在货名不影响可用性，但展示地址不能代替来路。可以请求人工复核，也可先停放。',4,2,[
    offer('check','出复核费','付十一营业币；档案站好感加一，登记检查风险减二。',{cash:-11,faction:'outpost',standing:1,auditRisk:-2}),
    offer('keep','留一张待核卡','暂停这个机会，不改变账簿。',{}),
  ]),
  event('shared-sandpaper','借一块粗砂纸','相邻柜台临时借两份料，现结但不再替你留晚间借用优先号。',5,0,[
    offer('provide','匀出两份料','支出两份料，现结二十六营业币，商网好感加一。',{cash:26,parts:-2,faction:'guild',standing:1}),
    offer('no','先保手上的委托','婉拒，不减声望。',{}),
  ]),
  event('shape-box','误领的空材盒','空盒本来没打算卖。店里愿意在摊位分一格，把尾料放进互助盒；不设回购要求。',4,3,[
    offer('receive','登记后领尾料','领一份料，街坊好感加一。每次机会只能登记一次。',{parts:1,faction:'locals',standing:1}),
    offer('leave','留给下一班','不领，也不让账房另作欠款。',{}),
  ],{reputation:{faction:'locals',atLeast:1}}),
]);

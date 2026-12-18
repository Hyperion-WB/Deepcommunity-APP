// Platform-neutral night-market catalog. Original jokes, not the source file's copied catchphrases.
// id | display name | art/category | guest pitch | physical finding | second finding
const common = `
tea-break-seal|摸鱼工歇纸符|paper|魏停把符朝里贴。「管不了主管，管得了我想坐两分钟。」|褪胶会翘角，覆纸后可留档|背面是维修组轮休表的废印边
praise-drops|绝口夸人糖盒|kitchen|段甜说可以顺便夸人。盒底写着别夸得像验收公文。|旧糖已清空，只能收铁盒|侧壁五个印点是邻店的回收记号
blue-weather-charm|小低压云挂|ornament|哪次难过都不必上秤，乌云本身倒有两钱重。|挂耳裂纹能用短绳分担|涂层遮了另一面，翻过来还有晴云
canteen-pair-bowl|饭搭子缺口碗|kitchen|戴双拿出两只一样的碗，硬说哪只都不是他的。|碗口有磕碰，不作饮食用具|碗脚各刻借用日期，缺一只也能归还
bad-advice-tongue|反面忠告书签|paper|他翻到署名，署名那行只写着「我当时也不懂」。|纸尖被水泡开，宜托片保存|另一面有旧读书会的撤稿页码
tame-silence-tab|闭嘴拉链贴|paper|洗衣机贴完还在转，老鲲倒先把准备讲的第三个笑话咽回去了。|黏胶只剩三分之一，纸嘴真画着一条拉链|背面有「先听完再说」的旧听证节目计时格
soft-idle-rest|今日无成就枕|cloth|旧主用了一年，唯一习惯是不给休息写心得。|枕芯压塌，可换普通纤维|缝标留一只空白姓名格，适合公用休息室
paw-stamp-clay|值班猫爪印|ornament|魏停说店猫拒绝签名，只同意坐在印泥旁边。|陶爪边缺角，湿印会拖糊|爪纹由石膏模手刻，并非真猫采样
round-cat-pad|压扁猫饼垫|cloth|坐上去不用叫它，这位猫饼已经把自己压得很扁。|中心毡打团，铺开能修平|底边有三道发散缝，原用途是茶壶隔热
notice-pennant|认领显眼小旗|cloth|她不是今天非得第一，只是总找不到集合队伍。|旗竿连套松动|布面编号是志愿队集合标，不是成绩
unready-question-card|不太理解翻牌|paper|要是把问号翻过去，背面也不保证写着答案。|卡角已卷起|背面预留「请再说一遍」，并非弃权
excavator-model-hat|微型挖土帽|ornament|工程师说，戴不进头是它这份工作最安全的地方。|纸帽薄，不能当防护装备|内壁土黄印是沙盘模型编号
backup-spatula|救场木铲|kitchen|他拿锅铲来，保证只替人翻饼，不替人背锅。|木边裂缝不宜接触食物|尾端磨成尺口，原来还有验饼厚用途
complaints-funnel|找票铜扩音筒|signal|退款可以谈，能不能先把那张票从袖子里放出来。|发声铜口松开，作陈列较好|里面夹空票根，番号属于故事采样
two-chair-audio|半边耳机线|signal|他分给朋友一边耳机，自己那边正好坏了，还挺体贴。|右线断路，左声道工作|原插口有可更换分线扣，并非双人认证设备
practice-stripe-medal|练习痕条纹章|ornament|跑了多少圈他没算，最清楚的是每一圈鞋都湿。|背针弯了不能佩戴|层层刻线对应不同材料试磨，并非竞赛名次
not-hot-fan|缓一下纸凉扇|cloth|凉不凉不知道，五句话内没人催他交件是真的。|扇脊折皱，能换纸骨|背面保留饮水处开放说明的旧字体
corner-peen|手作小敲锤|tool|胡修说这锤不保证一锤定音，只能跟你慢慢对齐。|木柄拧转，头部可重新固定|一道短划用作材料对比，不是承重标
rural-ceramic-tumbler|坡口村咖陶杯|kitchen|她卖杯也卖路边椅子的时间，后面那样现在不收费。|杯底釉裂，归展示品|坡口是过往耳杯改制留下的手工痕迹
so-be-it-fan|顺其自然折扇|cloth|他一开扇就少说一句，这份进步已经领货了。|末骨翘出怕夹手|折内卡片写着先把能修的那根修掉
quiet-sachet-casing|替人着想空香囊|cloth|别往里面放欠条，送人闻一点清新的就好。|旧内袋已取出，无气味保证|收口分两格，一格曾放车次纸签
small-result-scroll|小结果长卷轴|paper|卷着的时候像大功劳，展开写的是灯终于修好了。|短木轴咬住纸边，可重新裱|页首尺寸来自过期报修单
`;
const rare = `
gentle-spotlight-sash|值日显眼窄带|cloth|他借给收摊的人挂一下，说只是好辨认，不必发奖。|窄带起毛只能陈列或重包边|暗扣上留着临时路引的记号
two-seat-coupon|搭子双格纸证|paper|持证可以并排坐，许不许坐归两个人共同说。|骑缝打错孔，不能当凭证使用|两格都空白，只有借板号还在
back-off-prop|暂停一步戏台盾|tool|盾牌挡不住风，它只负责让演错台词的人退回一道线。|泡棉掉屑，不可作护具|侧面贴舞台线色，是老剧团排练件
drawl-whistle|慢读谢字笛|signal|摊主说这一口气吹不准，最好先当面道谢。|合簧漏气，音尚可调整|套筒没有录音，包装是节奏练习盒
lucky-cloth-envelope|好运落空锦袋|cloth|她拆开一看，三个月前缝进去的找零还在。|绸角走线，拆洗后再补|里外袋两个孔早改作零钱分类
bamboo-silence-block|离线电子木鱼|signal|没有联网，敲一下仍会把数字拨到加一。卖家说它记得次数，就是不记得你为什么心烦。|竹木外壳回音闷，计数槽可手动翻回|离线计数不读取个人数据，木型和数字轮可分别修理
gentle-rant-mask|临时吐槽面具|cloth|戴着可以先念一句废稿。摘下才开始说自己的事。|固定带松，不供佩戴演出|舌片夹当年巡演的彩排换位号
windbreaker-streamer|隔风彩绦|cloth|酷不酷不知道，侧风来的方向倒是全靠这段绸。|色块不耐晒，只作室内样绦|尾边系双扣，留存老货舱测风习惯
no-title-lanyard|只写名字工牌|paper|她给第一份工牌改了一个字，审批格全留给别人填。|名字位磨花，使用需可替换纸芯|注销角已打孔，别当有效工牌
slow-clock-gear|迟半刻齿轮|tool|命运说会转，它偏要先听完持续半拍的异响。|轮轴磨出毛面，不能装高载荷设备|刻点对应窗钟换班，不是计时证明
cobbled-dino|恐龙抗狼发条偶|ornament|发条走一格，木恐龙先动，小狼慢半拍。店主说两只从没对上过拍。|胶底起壳会偏摆|没有原歌曲或录音，靠棘轮动作表现节拍
rentable-cape|请借一下灯披风|cloth|她叫来一位公主，没演到接旨就帮别人把灯架摆好了。|内扣断线，不能反复穿拉|布边有戏服租借编号，非角色周边
vegetable-wicker-hamper|醒醒编篮|cloth|挖不挖另说，这篮子放下时记得把带路人的名字写对。|藤条缺一节，重物勿装|旧装的是菜园分种清单，不含船员地址
savory-coffee-saucer|闻起来像酱的杯碟|kitchen|搭档说咖啡没酒，最后他们先把调味瓶挪开了。|碟槽偏浅，只配陈列空杯|包纸纤维吸留旧咖啡烘味，无饮料配方
perplexed-metal-fish|顿住的问号鱼|ornament|鱼连着俩问号，铸模时只好把其中一只做了尾巴。|搪层掉一角，补色会留痕|转过来是问询窗口标志，不是护运徽
day-trip-harness|一日三站旧背包|cloth|他跑完三码头只拍了一张照片，是同桌正在睡觉。|肩带负重不对称，只宜摆展示|贴着已作废的换乘提示，不自带行程
small-lens-oracle|先求证玻璃小球|ornament|它读不到将来，但能看得出来桌面今天没擦。|球托槽宽，须补限位|球本来是低倍观察镜，泡点只能评级不影响用途
uncombed-stage-wig|台上乱头卷卷套|cloth|不摘帽也会显眼，这班发型自己安排出场顺序。|几处绳结缺固定，适合挂放|外壳纸签是匿名试妆位编号
whistle-frog-figurine|奶蛙修理手办|ornament|黄色绿眼的奶蛙歪着嘴，举手像是来修东西，实际上扳手拿反了。|陶底破一只脚，可重托|不是喷泡机器，原是维修学校晨铃旁的小摆件
crawl-frog-cart|阴暗爬行奶蛙车|tool|黄色奶蛙趴得贴地，推快了它也没什么起色，唯一的优点是不催后头的。|小轮轴内卡毛屑可疏通|与修理蛙无共用零件，原是静音运样模型
kneaded-whisker-ball|胡须团团软球|cloth|它还没有当上猫，也不耽误人先借那两根胡须。|软纤维起粒，洗时不宜拉须|长绒数量对应三种填充样便于对比
returning-grass-brim|借得到的旧草帽|cloth|售货人坚持要把帽子还给原主，除非他真的不淋雨了。|圈边开线，修后亦不抗雨|夹层遗留借帽卡，没有私人联系方式
shark-cart-rider|鲨骑马摇摇偶|ornament|布鲨骑着小摇马。问它为什么不在水里，卖家说马也没问。|摇马弧形木条松动，可补榫但不要封死摇摆|鲨鱼与小马是原配，单卖会把故事拆没
shell-buddy-blanket|龟友双面垫|cloth|怕朋友冷就翻一面。需要被子的时候别问是谁的壳。|里衬线磨断一小段|双面填充颜色是手作课的换工记号
melon-sliver-dialogue|瓜片两面戏罩|cloth|朝前是还没懂，反过来是已经听完。别直接替它点头。|束带退弹，需要低张力挂架|两面画线用的是旧店小戏对白记号，不含艺人图形
stage-stone-mallet|试声石纹锤|tool|他拍了一下说差不多，拍第二下是想听听木头会不会反驳。|其实是仿石木面，旧垫开胶|侧边双线是试声位置，不能当硬度标记
`;
const epic = `
lantern-score|暗廊的无词小谱|paper|长廊没有看台。留下的谱里最响那格没写音符，只画一盏灯。|最后一页受潮，不适合演奏抄谱卖|旧谱留跨夜值守的交接符，自创节拍不借现成歌曲
far-door-boots|为一扇门跑的旧靴|cloth|他跑到才知道开门人就站在脚边，等的是一起把箱子抬进去。|鞋底磨穿，只作展品|后系打着失物处统一改系结，可保留来历
same-start-medal|起跑线突出纪念章|ornament|最早到的人恰好站在门外，里面的人先给他让了个位置。|边角镀层自行再补过|纸托标明「到场者留存」，并非领先证明
glare-ring-dummy|工位逆光环|signal|把灯往上一抬，大家个人运气都没变化，倒能看见图纸了。|灯罩有退热点位，不按可用灯售|公共玻璃有指示亮斑标线，原是调光样
second-check-jade|补填旧签的回纹坠|ornament|档案人说可以重填，但原先那条错字别替他擦掉。|浅浮线有两种手工刀痕|补记纸条不是穿越凭证，是旧廊交班复核笔迹
ridge-clerk-mask|翻山小猪妖面具|cloth|他一门心思想下岭，后来先给没走成的同事留了排班条。|纸浆猪鼻脱糊，布带起毛，宜陈列|原创小猪伙计纸脸，背面夹着临时排班条，不是戏里原道具
tripod-kiln-charm|破鼎三足护符|ornament|两只耳、三条腿，腹上还留了一道裂。卖家说鼎能破，轮到谁先上可不能乱写。|裂口没有打磨，不适合贴身佩戴|双耳三足的旧鼎模型，展签保留了修缮的年份
reconciled-tin-cup|夜班互敬锡杯|kitchen|她说杯里只是温水，今天愿意坐下来就算一份礼。|杯沿压弯并有灰氧化，饮用前不得上架|两枚日期是轮班小祝词，不是销量标
alpine-wattle-duck|雪线卤鸭木标|ornament|从雪地出来先认脚印。店里这只一点不跑，只认摆盘方向。|木纹颈位过紧，易碰掉漆|来自小摊手作窗牌而非外来形象复刻
old-dynasty-ledger-token|古讼借钱戏币|ornament|他说祖上是皇帝。查了三只口袋，原来皇帝还欠公用棚拆纸钱。|翻边只有练刻槽并无货币功能|背铸词是剧团练习造工签，收据仍作无效展
rule-switch-grid|换格五子棋棋板|tool|黑子连成四颗，卖家说下一步别慌，他的技能是把茶杯从棋盘旁搬走。|右下格线磨浅，可重描|格点交叉处落子，木盒附自创规则，没有节目录音
woven-loom-pendant|织机纹样挂坠|ornament|两头的线穿对了，师傅说这样才轮得到它讲来历。|双孔有缺口，不能挂实物重料|机织样纹旁有两位手艺人的工序号，可分署陈列
puddle-frog-tableau|奶蛙看展摆件|ornament|一只黄身绿眼奶蛙蹲在金框底下。它看展看了半天，最后跟水坑里的自己点了个头。|景箱背板鼓起，需要疏湿|布景为原创站台水坑，没带名画覆刻
`;
const legendary = `
porch-signal-lens|晨巡开瓣光棒|signal|握把往上一竖，左右护瓣啪地打开，蓝芯亮了一下。借灯的人说回来后它只变成了工作台上的纪念品。|展开铰链松动，不当真正照明|白铜护瓣和蓝芯是原创道具，借用登记属于公共维修摊
workshop-strap-apron|折叠工场背带裤|cloth|他一推门先问袖子够不够长。裤兜缝窄了，今晚只够装一种记号笔。|帆布磨薄不得认作保护作业服|这是摊上独立布样，非装球的灰布背带
training-rebound-ball|锯齿缝练习篮球|ornament|场下能数三个落点，场上的秘密他说只放在普通记分纸上。|漏气为气门老化，补件后复测|这只无外套和储物牌，底线可用于示范修补历史
cream-lizard-rag|卷尾奶龙布偶|cloth|黄色布偶有奶油肚皮和钝钝的背脊，尾巴缝在身后，站起来才看得出它在认真充当值班吉祥物。|尾套开缝，棉絮从身后漏出|邻摊自缝的奶油色小龙玩偶，不带成品商标
yellow-corner-flower|小花圃泥纹黄花|ornament|别人以为到场就领花。他得先看看谁想给它换个不积水的盆。|塑纹土样可脱落，细脚重固定|窗格记号指向社区花架，无录音与歌词
shade-night-glasses|室内天光墨镜|cloth|嫌它看不清，他就把镜片举到灯下。摊主说现在又太亮了。|一片早改透明，不宣传防紫外线|原为夜场群演的标色镜框，不跟人指名
`;

export const NIGHT_WARE_TIER_ORDER = Object.freeze(['common','rare','epic','legendary']);
export const NIGHT_WARE_TIER_NAMES = Object.freeze({common:'常见',rare:'稀有',epic:'史诗',legendary:'传说'});
const HANDLING = Object.freeze({
  paper: ['旧纸杂货','夹层与来路','隔光托片','旧件文档室','拼字社'],
  kitchen: ['小厨房旧器','边沿与接缝','空置样架','街坊陈列柜','旧厨房课'],
  ornament: ['旧摊收藏','翻面找印记','修底与固定','边站档案柜','旧展陈馆'],
  cloth: ['布艺杂货','缝边与织标','拆线补扣','街坊借置柜','夜校道具库'],
  signal: ['声音与光学','检查接口标贴','试响与归零','值班展示台','修造练习社'],
  tool: ['旧工坊小件','磨损与加工签','拆件垫托','修造联社','机修夜校'],
});
const ART = Object.freeze({paper:'ticket',kitchen:'glass',ornament:'badge',cloth:'ticket',signal:'radio',tool:'relay'});
const tiers = {common,rare,epic,legendary};
const baseByTier=[30,48,75,112];
export const NIGHT_WARES = Object.freeze(NIGHT_WARE_TIER_ORDER.flatMap((tier, band) =>
  tiers[tier].trim().split('\n').map((row,i)=>{
    const [suffix,name,kind,pitch,damage,provenance]=row.split('|');
    const [category,sourceLabel,fixLabel,asIs,repairTo]=HANDLING[kind];
    const base=baseByTier[band]+((i*7+3*band)%17);
    const asking=base+10+(i%5)*3;
    const restoreCost=7+band*3+(i%4);
    const archiveFocus=(i+band)%3===0;
    const asIsOffer=base+9+(i%5);
    const archiveOffer=base+(archiveFocus ? 29 : 14)+(i%9);
    const restoreOffer=base+restoreCost+(archiveFocus ? 15 : 25)+(i%7);
    const repair=Object.freeze({label:fixLabel,parts:restoreCost,cost:restoreCost,
      delta:restoreOffer-asIsOffer,detail:damage});
    const inspected=Math.max(4,Math.floor(base*.12)+(i%5));
    const listed=Object.freeze([
      Object.freeze({id:'repair',label:fixLabel,detail:damage,delta:-inspected,impact:inspected}),
      Object.freeze({id:'source',label:sourceLabel,detail:provenance,delta:0,impact:0})
    ]);
    const destinations=Object.freeze([
      Object.freeze({id:'as-is',label:asIs,offer:asIsOffer,end:`「${name}」保留旧样交给${asIs}，把能确认的来历和局限分开写。`}),
      Object.freeze({id:'archive',label:'夜集出处簿',offer:archiveOffer,requires:'source',
        end:`来路栏补上「${provenance}」，旧貌原样入档；不把记录编成稀有度证明。`}),
      Object.freeze({id:'restore',label:repairTo,offer:restoreOffer,cost:restoreCost,
        requires:'repair',end:`经柜台修整后，「${name}」到了${repairTo}，修补部位有记录，不冒充原件。`}),
    ]);
    return Object.freeze({
      id:'night-'+suffix,name,tier,kind,art:ART[kind],category,pitch,asking,ask:asking,base,restoreCost,repair,
      material:category,condition:damage,inspections:listed,clues:listed,destinations,
      resale:destinations[0].end,archive:destinations[1].end,restore:destinations[2].end,
      return:`客人把「${name}」系回旧纸包，来路和状态没被当成成交承诺。`,
    });
  })
));

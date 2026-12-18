// Original authored campaign for a self-contained virtual shop.
// Genre references: the shopkeeping loop and faction pressure described on the
// developer's official Probably Stolen store page, not its characters, text or art.
// World: the retired tide gate at Seventh Street. All prices are virtual silver.
export const SHOP_CAMPAIGN_NOTES=Object.freeze({
  milestones:[
    {id:'test-shift',name:'先养活这张柜台',from:1,to:5,goal:'跨日供货、标价、来客预算、修复和仓位开始产生真实取舍。'},
    {id:'split-order',name:'三种账本',from:6,to:11,goal:'合作社求可用，商会重批量，档案站重可追溯；卖什么决定下次见到谁。'},
    {id:'open-counter',name:'谁还会回来',from:12,to:18,goal:'审查与供需变化实际落在持有物和结算上，资金不足可改经营线而不清档。'},
  ],
  factions:{
    locals:'街坊合作社接受功能明确、负担得起的旧物。记录原主不等于公开原主。',
    guild:'站货商会肯为一致的规格和可交付成色加价。小订单也可卖，不强买一整批。',
    outpost:'航史档案站为可追溯的原态付钱。修成新品有时会毁掉最值钱的旧痕。',
  },
  pacing:'每次来只需决定下一口价或先查一件；日历是日班而非现实日期。不建议靠空守长租、动态加价或自动售卖充时长。',
  recovery:'未查清的货下架等待白单/转交，已查清或低价淘剩继续做一笔；一次失误不删存货，不发真钱。',
});
const clue=(id,label,detail,discount=0,evidence)=>({id,label,detail,discount,...(evidence?{evidence}:{})});
const repair=(parts,delta,label,detail)=>({parts,delta,label,detail});
const row=(id,name,art,category,base,description,condition,provenance,clues,work,workshop)=>Object.freeze({
  id:'stock-'+id,name,art,category,base,description,condition,provenance,clues,
  ...(work?{repair:work}:{}),...(workshop?{workshop}:{}),
});
export const SHOP_ITEMS=Object.freeze([
  row('tea-kettle','双嘴夜班壶','tin','utility',74,'给两头装货台共烧一锅水。细嘴是后来补的，粗嘴原本只给茶桌。','能升温；粗嘴夹漏','clean',[
    clue('spout','试空转壶塞','细嘴锁稳；粗嘴软垫老化。不能两边都当完好报价。',13),
    clue('leaf','夹起原退换条','班长签为工位退役用品，全件允许转手。',0,'clear'),
  ],repair(1,15,'换粗嘴垫','不改原嘴口尺寸，装上普通垫；开火前需按日常器具复验。')),
  row('cushion-lamp','隔窗暖座灯','beacon','utility',86,'只照窗外的一半，另一半留给在等客车的人靠着休息。','电池更新；底架歪','uncertain',[
    clue('brim','辨两个罩缘原高低','高低不是撞缺，遮住的那一侧故意暗。底脚另有真磨损。',14),
    clue('permit','对施工签收联','老候车室主动报废，小灯不含原电源号，附转让授权。',0,'clear'),
  ],repair(2,18,'换底脚不换灯罩','修座平稳，依旧只照外窗这一边。'),{
    parts:2,delta:25,name:'留暗位的候车台灯',label:'隔班整备候车台灯',
    detail:'用两枚零件稳底架并校光；次班交回同一架灯，旧遮罩和来路证明不变。',
  }),
  row('handcart','退班托物滑轮车','tin','utility',85,'以前只推空箱。轮子左低右高，装上还剩一块货架的位置。','推行不直；轴未断','clean',[
    clue('spin','架起空车转一圈','左轴承松，直走会向冷库角上偏。',16),
    clue('stamp','读班组退役清单','三轮车同批退役，只有这台留原木底托，处置签盖对本机。',0,'clear'),
  ],repair(2,23,'换一只软轮轴','恢复直线空载，木底托旧痕保留。')),
  row('pocket-clock','剩三分钟的薄挂钟','watch','utility',64,'厂里多装了一格红线，过整点只提前招呼一次。','短针轻浮；末档响','clean',[
    clue('sweep','观察短针走到下沿','轻浮但不断走，原有红线提示并非故障。',10),
    clue('clockbook','找同号领用联','走过夜校仓库，退还申请已经由全班签过。',0,'clear'),
  ],repair(1,13,'固定短针套','旧红格继续留在表盘上，不误报校时时间。')),
  row('day-vent','两档窗台通风筒','tin','utility',92,'高档吹动纸签，低档只换一点空气。隔壁开门会遮住高档。','低档可用；高档抖','uncertain',[
    clue('mesh','隔罩试高档','抖从罩边来，不是通风口堵死。收货要留支架修复费。',19),
    clue('label','打开纸标签活页','供应人有馆方旧物处置单和相同的罩标，无受托人未还。',0,'clear'),
  ],repair(2,22,'换防抖托圈','配合低档吹风说明，相邻窗不再抖。')),
  row('solid-shelf','平码寄件小搁架','tin','utility',83,'背后四格不一样深。长条和短盒各有位置，画数不是总容量。','三格稳、一格降承载','clean',[
    clue('niche','比各托格缝隙','第四格短了一指，承托轻小件无碍，大件得加托板。',16),
    clue('invoice','核捐完展后移交单','展方赠出的是搁架，不含旧卡中留名的个人寄件。',0,'clear'),
  ],repair(1,15,'加一整条轻托','修后第四格仍更窄，挂牌说清实际尺寸。')),
  row('blanket-box','晚车薄绒保温匣','tin','utility',97,'外箱栓扣力气很大，内衬却容易折。两次计租后才允许把旧匣退库。','外壳硬、内衬缺角','uncertain',[
    clue('lining','把内衬摊平','拐角缺了一块，保温能力降半档；单体仍能挂架。',19),
    clue('return','对两份归还署','原匣主把壳转给轮渡，衬由持有人授权一并出售，此次双章齐。',0,'clear'),
  ],repair(2,20,'补旧衬缺角','只补轻保温，不冒称规定用途的封存品。')),
  row('seat-warmer','脚边候位暖垫','battery','utility',71,'晚点才开热，给等太久的人临时搭脚。不是自动预约座位的设备。','线皮好、脚垫偏软','clean',[
    clue('gauge','测关机降温','温控不冲高，软垫翻卷；不能给重量测试当原样。',12),
    clue('custody','验候车组发票','同号归合作社旧物清单，附可再使用且不作专用保障的备注。',0,'clear'),
  ],repair(1,16,'加修卷边扣','留原档位，不改真实供热指标。')),
  row('safety-counter','门口独立号次牌','beacon','utility',112,'既能单边闪光，也能把亮度调暗。搬回去不需要接任何名单。','一格显示空、识字端完好','uncertain',[
    clue('demo','隔半步看空档','闪光的位置少一个字，改排位之前先告知现场不要默记。',21),
    clue('license','查样机处置点票','样机物权已交实际持有方；旧日统计记录曾由原处清空，不含到场姓名。',0,'clear'),
  ],repair(2,23,'换一格数面片','只换本机数盘，调暗仍有效。')),
  row('low-power-reader','半白屏夜岗读片机','radio','utility',104,'晚间不开亮屏也能读旧工单。最爽的地方是拿起就看，最麻烦的是有一边像关着。','侧灯退化；离线可读','clean',[
    clue('screen','切离读屏角度','侧光较暗，画面不闪；远视会费劲，成色应单列。',17),
    clue('paper','看报废证和原业主收款联','报废证授权卖本体，不带旧记录纸。机器已单纯作为读片机。',0,'clear'),
  ],repair(2,24,'换旧侧光条','能读整行但不假称有联网或新栏目。')),

  row('brass-rail','两个青铜导轨座','battery','parts',62,'绑定的一对都有第七街旧漆。曾在邻铺两格试着拼成一条整滑道。','两边能配、右片弯','clean',[
    clue('jaw','对调两节试空配合','右节一口垂下来，修时只导正不磨孔。',15),
    clue('lot','对料架转移单号','退出料架有原料号，旧漆只辨侧位，不意味私借。',0,'clear'),
  ],repair(2,18,'松复两节座口','重新空推一次，原漆用透明罩护住。')),
  row('roller-cage','丝线滚轮托','battery','parts',58,'上批货改线后留下的托，一片磨得比另一片透明，不能只凭大图估价。','外托松；无备扣','clean',[
    clue('clear','比内侧亮面','亮面长期擦压，所以不是保养新漆。换数据不等于换整套机器。',12),
    clue('transfer','拆包留货架签','旧工序撤销单批准售出托，不附任何来料订单。',0,'clear'),
  ],repair(1,13,'换易掉的短扣','短扣能锁住，不增加以前不存在的承载评级。'),{
    parts:2,delta:19,name:'已归一尺寸的双轴滚轮托',label:'隔班归调两侧滚轮',
    detail:'次班完成两侧归调；只列可配规格，不替它声明完整原配。',
  }),
  row('copper-meter','电风箱旧校傍块','battery','parts',75,'老供电师说它只彼此比位用，别拿活动区当所有点都是气密。','一端偏弹、有补焊','uncertain',[
    clue('shell','比时序引线的留痕','补焊落在测试脚，公开按工程修复件；原测试通过日期不能套给它今日状态。',18),
    clue('invoice','跟踪二道退件审批','两位原班负责人都认可拆件售出，拒绝把补焊的数据传给对外测量。',0,'clear'),
  ],repair(2,17,'重做测试脚托','内部标说明，不改原锚点位置。')),
  row('mag-coil','打过退役孔的磁簧组件','battery','parts',88,'有人只喜欢它的厚漆。原料房调拨单没有填最后一个号，正好值得翻。','线圈完整，外围失片','disputed',[
    clue('cut','看两孔的工位标位置','原始孔是退役操作，后钻孔才是定位；不能证明半成品已获转售。',18,'missing'),
    clue('restore','对原料房撤销第二联','一件借给夜校用于培训，投产位仍属值班部。老鲲的转述不作授权。',0,'disputed'),
  ],repair(2,13,'补绕体保护盒','保护线圈，不改变待查的出库状态。')),
  row('valve-dial','旧气闸仪表空盘','compass','parts',79,'活闸台早换触屏。取了空盘，实际控制能力没随表被带下来。','外架轻弯、显示无电','clean',[
    clue('cap','验空盘的转动范围','盘下真没连控件，故障点在旁道边框，不按工作表卖。',16),
    clue('tag','回查拆架二联','旧仪表由安全岗批准退役；仅售无动力外壳。',0,'clear'),
  ],repair(2,20,'翻直空盘壳边','空盘照旧无工作接口。')),
  row('sleeve-belt','短结工织限宽带','battery','parts',56,'过两个轮子的最终导带，退役是因为仓库换了宽版。','纤维弹性低；扣可用','clean',[
    clue('strain','试弯旧带三格','折位泛白，按展示件交易，仍有好扣可拆。',10),
    clue('receipt','对旧带配件售出栏','旧带不随正在生产的某一批产品，维修书里批准作练习件。',0,'clear'),
  ],repair(1,11,'换掉强磨外扣','旧工作痕保留，用在非服役的摆架。')),
  row('neutral-stabilizer','装配台双孔均衡架','battery','parts',98,'断断续续做了两周，本来可以在两个房间借。换完屋顶后来谁也不用这架了。','左孔紧，右孔破棘','uncertain',[
    clue('right','用样杆试右破口','右棘仍缺一点，精密对位的出价须扣定位修复。',21),
    clue('return','核原借用两押签','两个房间共用，最后一位原物主已在归还柜确认直接转让。',0,'clear'),
  ],repair(2,24,'加右孔外环定位','只恢复同尺装配，不假称增设精密新规格。')),
  row('cold-baffle','寒窗冷雾导片','lens','parts',94,'蓝焊缝曾逐班划过。老狐狸没来，没法确认是哪天把背面抄进保修簿。','薄片磨白；焊缝未裂','disputed',[
    clue('trace','看焊下较深的工号','磨痕说明修保期间曾拆过，工位号还没经过原料部门清免。',19,'missing'),
    clue('handoff','对维修承接的有效说明','确实做过维修托管，不等于原机同意将片交付当前喷雾配套。',0,'disputed'),
  ],repair(2,17,'更换弧形托架','不改变工位编号和保全状态。')),
  row('paddle-gasket','两条停用的翻板胶条','battery','parts',61,'新旧两条的止挡不同，买的若只是留一条挡声音，倒不用整套。','右条变硬；左条新粘','clean',[
    clue('fold','逐条折到标示位','右条老化宜保形。按左条可用于练习，不报价两条同成色。',14),
    clue('strip','能否对上退役装配箱','两者都从非在岗展示板下架，牌号与跟箱符。',0,'clear'),
  ],repair(1,14,'补配适用卡齿','让摆样板上的新旧条都能卡住，不承诺旧料寿命。')),
  row('used-cable-case','迁线留下的短索盒','radio','parts',107,'三十条一小捆，长短和料号全不是一回事。老鸦喜欢给最粗的那根另贴金边。','十六段可同用；两段需剪边','uncertain',[
    clue('gauge','逐隔两格比索头','短索规格不统一，不能按整盒同批算，统计可重复用了几段。',23),
    clue('decl','看迁线路批量处置联','迁完后按「杂件拆卖」清零出库，不附旧客户联系表。',0,'clear'),
  ],repair(3,28,'归一可用的外接座','修的是能配的十六段，原杂项卡不撕。')),

  row('folding-docket','有半枚雨印的港务回条','logbook','archive',91,'一面留她送过货的字；背后登记原所有人同意的是只展不转。','角发花，证明联可分','uncertain',[
    clue('water','隔灯看雨印露位','湿印是来源，不是恶意擦单。少一条版角则便宜处理。',13),
    clue('scope','逐条看持有人许可','允许将旧回条作为匿名档案移交，但不能以此主张原托管货也归你。',0,'clear'),
  ],repair(1,-11,'覆一层新衬纸','更好看，但后来的档案买家可能不作原态记承办印。')),
  row('brass-token','两色薄铜候位牌','token','archive',76,'同一个号，一张写海侧、一张写街侧。换班的时候地址是成对的。','错位绿锈，号码清楚','clean',[
    clue('paint','照深浅漆接缝','深浅绿用于区分队列。号多不代表能放更多人。',8),
    clue('record','比旧批退役表边角','同号成对退役并准许收藏，真实取件号已从服务使用取消。',0,'clear'),
  ],repair(1,-9,'做平整擦亮处理','新反光好看，但原色差弱了，保真收藏价会掉。')),
  row('archive-fob','收条见证轮空模','key','archive',107,'轮上两个起齿专用于记开窗时段。原见证人同意展示，不保留其联系方式。','无在用齿，双纹浅','uncertain',[
    clue('width','量宽齿位置','两格只是室内展示尺寸，不操作任何现役锁具。角起圈须清。',16),
    clue('handoff','比对两班同意回执','同意公开流程和器物、不同意公开本人号。原岗位已双签退役。',0,'clear'),
  ],repair(1,13,'修外夹而不补齿','保存旧纹，令无齿样模更好陈放。')),
  row('quiet-film','被截去一秒的排练片','radio','archive',121,'空拍和换词保留在两卷里。老导演想让人知道最后的雨不是演员忘词。','原录可读，复制比原件清','uncertain',[
    clue('time','校两卷日期错码','两卷不同批，展的时候不能拼成一段从未发生过的台词。',19),
    clue('usage','核按本人确认的匿名副本','三位出声者同意匿名说明，片芯可入馆不允许对外发布字幕原稿。',0,'clear'),
  ],repair(2,-15,'换干净映带外护套','擦净标签有利于运输，但不再满足旧卷用品的保真场合。')),
  row('ticket-fold','填反一格的码头号册','logbook','archive',96,'原标题和后来换的一行都没擦掉。商会想只卖干净的抄本，站里要原改单。','折痕多，行间可辨','clean',[
    clue('lining','侧看横竖文字墨面','颜色先后不同，不能拿改后字替代差异记，另备纸夹才可展。',12),
    clue('owner','核放行版本的更正签','旧名称虽然错过，署理更正文和授权过户证明各自独立。',0,'clear'),
  ],repair(1,-13,'重新压平行间褶','原签和前后的折痕连接变浅，单纯漂亮不是原态。')),
  row('route-glass','七码头涂改路线片','lens','archive',129,'玻璃内两根线，一根靠近窗，一根在原来会议台下面。料号都存在，不必擦一根才算读得懂。','旧色可见；左角发粗','disputed',[
    clue('layer','对正反两路贴色','图刻没有被涂擦，一半新的线和一半旧的线合法并行。归属不因这条变。',20,'missing'),
    clue('proof','取每面由不同部门开的单','街侧准展海侧受托；当前出售整块还缺第二份同意。',0,'disputed'),
  ],repair(2,-17,'抛掉左角粗棱','做定时展示更安全，但抛伤原刻并不补授权。')),
  row('tide-blank','未填姓名的潮汛小板','map','archive',101,'退潮记录写过设备编号，不写个人。石墨擦出浅浅空栏，上架前先辨哪栏一向就是空脚。','浅刻留边、支架换过','clean',[
    clue('cut','比空栏正常厚度','这里从未有墨，别加补录猜当时是谁。支架不再属原件成套。',14),
    clue('plate','看海事台退出公告器具联','板可出手，原海事表中人工值班备注不随架。',0,'clear'),
  ],repair(1,-9,'换更亮的刻录底','更容易读站号，但原始浅线会淡，做普通展示较好。')),
  row('blue-indicator','防雨罩留下的蓝指针','compass','archive',108,'指针在照片中出现了三次，最后一次明明没在原机的那一格。','旧针尖向里，离机交易','uncertain',[
    clue('aside','看针与套轴的不等高','针被换手转过一圈，不能代替原机时刻证据。',17),
    clue('append','找离机出售时的收条背','外拆后所有人清楚批准小针留存。附文字只有本人同意的针位解释。',0,'clear'),
  ],repair(1,11,'加保形轴托','免损方向不补原刻号。')),
  row('silt-plate','短程吊牌背的潮痕','token','archive',114,'没来得及搬走的据号牌。牌背有潮痕，两张联的去向栏不完全一样。','铜后挂盐；裂缝浅','disputed',[
    clue('scale','看潮痕侧面的旧摆位','主体没有断，同号却曾拆进两件抵押物。清洗不改变这两张联。',19,'missing'),
    clue('owner','分别核租赁和受托文件','两张联只授权代保管一次。物主未许可拿整牌去公开卖。',0,'disputed'),
  ],repair(2,-12,'修挂盐处的外托','保护实物展示，不改变待核归属，原成色打折。')),

  row('overalls-ball','背带裤的篮球','tin','novelty',68,'背带比球新，重口袋比轻口袋更爱朝地面。没人保证穿上会打得更好。','球能弹，左兜重','clean',[
    clue('bounce','拆带各试一下弹性','弹跳本身正常，偏转来自放在左兜的旧借柜牌。',10),
    clue('slot','核旧俱乐部的小纸牌','球已准处理；纸牌取出归器材员。按分离后的合法球体交割。',0,'clear'),
  ],repair(1,15,'缝能拆开的便携带','不换设备的人物形象、只做原背带的功能接手。')),
  row('fizz-frog','奶泡蛙','beacon','novelty',86,'圆肚青蛙形家电，吐空气小泡。谁也没保证它会当主厨，只有两孔出气很稳定。','第三喷位堵，旧壳完整','uncertain',[
    clue('nozzle','检查三个干气口','第三孔有积渍；这批旧机不直接处理饮料。',15),
    clue('ticket','看试作厨房退回条','作者同意按非食品用途出售展机，无原角色或外部品牌署名。',0,'clear'),
  ],repair(2,19,'修成仅干泡示范','两个稳定档不加液体，第三位重新出气。')),
  row('muted-block','静音电子木鱼','musicbox','novelty',59,'屏会数，壳会响，主人真的调到静音只是想留一会空白。','一缺脚垫，屏计重按','clean',[
    clue('quiet','把静音档按一短阵','屏只记键，不记姓名；底脚少一片反而砸响。',10),
    clue('owner','读个人代办收条','前人主动出售电子壳，底面不露个人卡片。',0,'clear'),
  ],repair(1,13,'补两块软底托','解开桌面噪声，还留静音档。')),
  row('short-meeting','反向会议计时器','watch','novelty',78,'开始键标了半圈，续时键被换成够用。老鲲把盘倒转了两圈才看清朝向。','现有五分挡略偏','clean',[
    clue('pointer','试短档的收尾','归零只响一遍，五分挡偏，不能承担严谨计时。',13),
    clue('office','确认会议组公开处置联','仅设备处置，任何店内谈话内容都不是钟的附属文件。',0,'clear'),
  ],repair(1,13,'修短档约节片','只令结束轻响，不对着外间做额外提醒。')),
  row('waiting-mark','延期受理的橡皮章','token','novelty',71,'按下去不是拒收，章面专门刻着另找哪张部门日期。「等一等」曾是个真实流程。','右刻轻，底部松动','clean',[
    clue('ink','废角盖一遍松紧','右边面对膜版太浅，有一个角不能识别。',11),
    clue('manual','看非在役制式说明','旧章作橡胶摆件，无覆盖生效凭据的权限。合法私有展示。',0,'clear'),
  ],repair(1,12,'换无权限说明面','磨损表面保留原样，不复刻章效。')),
  row('empty-refill','自动续杯的空杯套','tin','novelty',59,'明明一滴没有，灯下看袖口却一直满。装在柜台给人证明看见一圈不是收到水。','接口断边，亮片还在','clean',[
    clue('lens','调灯看倒影形状','反光是布线，完全不自动加水；缝线在杯侧松。',9),
    clue('maker','问杯套做者留的许可','原物主想售这个样套，背扣用的是手缝，不借外部品牌。',0,'clear'),
  ],repair(1,12,'缝紧杯套开边','保留一圈光，说明仍需要实际倒水。')),
  row('slow-bell','慢半拍的撮合铃','musicbox','novelty',69,'先点头还是先谈条件？老鲲卖铃不卖保证。它时常等人改主意后才响。','弹片粘，不适合作报警','uncertain',[
    clue('delay','比按击到回响距离','响声慢半拍来自簧片粘，不能负责任何即时通知。',13),
    clue('stall','看摊主的铃归物签','摊只押过托架，本体已明明白白的解除代存可售。',0,'clear'),
  ],repair(1,14,'清理旧簧接点','修好早一半拍；响起不代表双方同意买卖。')),
  row('paper-fern','光线一变就亮的假盆栽','musicbox','novelty',84,'纸叶不喝水，感光灯不认是谁。老鲲当年每次听到它响，都说也许是云过去了。','底盆缺脚，感光简单','clean',[
    clue('shadow','用纸遮一次感光点','只响光暗变化，不留可识人信息。底盆少平衡脚。',14),
    clue('plant','查共享工位发放转卖意向单','旧同事同意搬走装饰；桌面设备不随它出售。',0,'clear'),
  ],repair(2,19,'配平缺脚底座','触窗只亮低位，不多读取周围。')),
  row('thread-ruler','会为歪边鼓掌的校布尺','compass','novelty',96,'校不准线才响一声。原来做者只想告诉学徒手的位置偏了，不是真会给体力和工资打分。','一处开边，内笔能转','uncertain',[
    clue('tip','转布边符号三下','响来自贴斜，轴压出白刮迹。不能叫精密辅具。',14),
    clue('studio','查原做者同意的展品售签','校布尺和具体师傅、厂牌无关联，样件可买卖给教学。',0,'clear'),
  ],repair(2,21,'导正浮起的轴垫','保留歪边提示的玩笑，不作计量承诺。')),
]);

const offer=(id,item,supplier,ask,{faction,requiresRep,note}={})=>({id,itemId:'stock-'+item,supplier,ask,
  ...(faction?{faction}:{}),...(requiresRep==null?{}:{requiresRep}),...(note?{note}:{})});
const customer=(id,name,faction,wants,budget,note,needs={})=>({id,name,faction,wants:wants.map(k=>
  ['utility','parts','archive','novelty'].includes(k)?k:'stock-'+k),budget,note,...needs});
const sale=(itemId,text)=>({if:{itemId:'stock-'+itemId,outcome:'sold'},text});
const held=(itemId,text)=>({if:{itemId:'stock-'+itemId,outcome:'held'},text});
const rep=(faction,atLeast,text)=>({if:{faction,atLeast},text});
const clear={requiresEvidence:'clear'};
const original={requiresEvidence:'clear',preserve:true};
const inspect=(id,title,threshold,strict=false)=>({id,title,threshold,strict});

export const SHOP_DAYS=Object.freeze([
  {
    id:'shop-01-first-window',title:'01 · 开窗用旧卡',rent:25,
    brief:'租进来的头一夜，店门只够开一半。林迟要一只能倒热水的壶，老鲲想让你先收个「说没坏也不算坏」的东西。顾客只买你真正摆上台面的货，隔天还可以接着等。',
    demand:{utility:10,parts:0,archive:-6,novelty:4},
    offers:[
      offer('d1-kettle','tea-kettle','林迟 · 街坊旧器袋',47,{faction:'locals',note:'粗嘴需一枚垫。修好值多少，先看后场的真实出价。'}),
      offer('d1-stamp','waiting-mark','老鲲 · 店口杂摊',35,{note:'只能做练习，不当正式凭据。'}),
      offer('d1-roller','roller-cage','阿契 · 散件小车',28,{faction:'guild',note:'外托坏一边，学徒只问有没有两枚扣。'}),
      offer('d1-ticket','brass-token','秦白 · 老号架',43,{faction:'outpost',note:'两块应同柜展示、号码不对应活人。'}),
    ],
    customers:[
      customer('d1-locals-kettle','汀阿姨 · 夜车摊','locals',['tea-kettle'],96,'粗嘴也许得换垫，今晚先用细嘴。实物已试过升温，成色旧完全能接受。',{minValue:70}),
      customer('d1-parts-open','修门学徒·小咸','guild',['parts'],70,'借过相同滚轮，今晚给我看只一只脚也能估。',clear),
      customer('d1-doc-open','徐白 · 夜岗清点','outpost',['brass-token','archive'],102,'能追溯来路的两侧号签，不一定今天送到原位。',original),
      customer('d1-odd-open','老孙 · 写退名单的人','locals',['novelty'],64,'喜欢会在格角打响的东西，准不准不拿去作正式回执。'),
    ],
  },
  {
    id:'shop-02-hinge-steady',title:'02 · 仓架响一声',rent:27,
    brief:'小咸从外街搬来一台滑轮车，整车推偏半步，配件盒却很便宜。展示位比仓架更紧，摆错档，一样的标价也卖不出。',
    demand:{utility:7,parts:14,archive:-10,novelty:-2},
    offers:[
      offer('d2-cart','handcart','阿契 · 料房小车',56,{faction:'guild'}),
      offer('d2-seat','seat-warmer','闻禾 · 夜候座',41,{faction:'locals'}),
      offer('d2-rail','brass-rail','小咸 · 两节轨',36,{faction:'guild'}),
      offer('d2-fern','paper-fern','老鲲 · 纸草盆',57,{note:'只感明暗，老鲲演示时只用一张纸。'}),
    ],
    customers:[
      customer('d2-yardcart','林迟 · 出车备件','locals',['handcart','utility'],110,'先看装货小车，店里如果只有轻用旧器也能按预算挑。',clear),
      customer('d2-dual-rail','雍宁 · 物料打包','guild',['brass-rail','roller-cage'],95,'靠一次出行收最能同批配合的件；整买不要求你给我个人信息。',clear),
      customer('d2-seat-buy','孟河 · 候车口','locals',['seat-warmer'],91,'上次排到末班时脚靠的那只垫。保温不热也行，绒边不要割鞋。',clear),
      customer('d2-fern-buy','何栈 · 窗边旧品','outpost',['paper-fern','novelty'],100,'要一件识别明暗的比对装饰。不能一亮就说认出背后的人。'),
    ],
    followup:[
      sale('tea-kettle','汀阿姨先用细嘴给新来运货的人倒了两轮水。她拿着说明去配粗嘴垫，没有因为套着旧壶就怪你没卖新货。'),
    ],
  },
  {
    id:'shop-03-the-water-record',title:'03 · 借柜台，不借姓名',rent:30,
    brief:'候车口的水台刚跑通，照明货价涨了些。一切可以借旧的却不都能转售；晚班送来一件有退役孔的磁簧，附的偏偏只是培训借条。',
    demand:{utility:3,parts:13,archive:17,novelty:-10},
    offers:[
      offer('d3-mag','mag-coil','陌生货手 · 包角签',37,{note:'低到像白送，问完原单位再决定摆上柜。'}),
      offer('d3-lamp','cushion-lamp','唐遥 · 撤离窗小灯',48,{faction:'locals'}),
      offer('d3-seal','folding-docket','孟河 · 揭封联合',64,{faction:'outpost'}),
      offer('d3-belt','sleeve-belt','雍宁 · 废带柜',32,{faction:'guild'}),
    ],
    customers:[
      customer('d3-lamp-buy','秦白 · 里窗留位','locals',['cushion-lamp','utility'],118,'灯的遮暗侧是设计，不把店里半个窗口照亮才好。',clear),
      customer('d3-sleeve-buy','小咸 · 小课托条','guild',['sleeve-belt','parts'],78,'练一遍有什么好损的，找能说明来源的一条就够。',clear),
      customer('d3-archive-buy','秋阑 · 雨印目录','outpost',['folding-docket','brass-token','archive'],129,'只收有准移交的原态。查到封条不等于单独取得其货。',original),
      customer('d3-stamp-buy','老孙 · 书签对样','locals',['waiting-mark','novelty'],58,'找上一批能写明只是旧摆件的章。'),
    ],
    audit:inspect('audit-d3-handoff','夜班物权抽查',4),
    followup:[
      sale('tea-kettle','汀阿姨第三晚把双嘴壶的处置签放到档房柜外。细嘴已经能给出车班倒水，粗嘴修到哪一段还在纸上写着。'),
      held('tea-kettle','双嘴壶有一次暂存凭据。汀阿姨带来可拆开的晚茶订单；壶若仍未转手，修复或留原都可当面说清。'),
      rep('locals',2,'街坊托话，只求该修好的能诚实摆出来，不求每件都留没磨损的面。'),
    ],
  },
  {
    id:'shop-04-before-rain',title:'04 · 饶过一份来不及干的胶印',rent:29,
    brief:'港雨让账册商单变多。同一段历史的正本如今卖得比一件实用器贵，但前提是没有为了「好看」擦掉原态。',
    demand:{utility:-9,parts:2,archive:22,novelty:1},
    offers:[
      offer('d4-fold','ticket-fold','徐白 · 待更正的号册',59,{faction:'outpost'}),
      offer('d4-timing','pocket-clock','阿契 · 夜班换桌',36,{faction:'locals'}),
      offer('d4-meter','copper-meter','货站联编 · 验配柜',46,{faction:'guild'}),
      offer('d4-frog','fizz-frog','老鲲 · 厨窗冷口',47,{note:'只演示干气泡的原机，试验做在托盘里。'}),
    ],
    customers:[
      customer('d4-doc-raw','秋阑 · 职变小档','outpost',['ticket-fold','folding-docket','archive'],144,'露出的原态要可证。贴满新叶片只会让我错过真正的更改时间。',original),
      customer('d4-test-block','柏桥 · 类比工尺','guild',['copper-meter','parts'],102,'收标准说明齐的校傍块，不拿旧测度做今日质量凭据。',clear),
      customer('d4-clock-cross','汀阿姨 · 换班报时','locals',['pocket-clock','utility'],88,'晚点回茶台，报一次就行。谁固定住短针，我多出一点。',{minValue:63}),
      customer('d4-frog-brief','小弦 · 夜校第二摊','locals',['fizz-frog','novelty'],116,'一出泡停得住的小机器。写明不能拿来售饮，这段演示我愿留。',clear),
    ],
    followup:[
      sale('folding-docket','孟河已看到匿名版摘录，原受托货不被当能卖的附带物。他带来另一份笔尖更清楚的日期。'),
    ],
  },
  {
    id:'shop-05-price-difference',title:'05 · 今夜要算哪一笔',rent:34,
    brief:'短件商要今天带满盒；值班桌则只找可靠的一件，不肯买成堆的无名东西。上架两件用在何处不必一样，柜柜都贴最高价可就撞上预算了。',
    demand:{utility:4,parts:19,archive:-8,novelty:3},
    offers:[
      offer('d5-cable','used-cable-case','雍宁 · 迁线路送件',63,{faction:'guild'}),
      offer('d5-nap','low-power-reader','祁澄 · 读片台',64,{faction:'outpost'}),
      offer('d5-belt','sleeve-belt','小咸 · 限宽带余样',30,{faction:'guild'}),
      offer('d5-ball','overalls-ball','老鲲 · 夜校余件',33,{note:'先把寄在兜里的牌和球分开估。'}),
    ],
    customers:[
      customer('d5-boxing-one','雍宁 · 第一批拣件','guild',['used-cable-case','parts'],146,'有能配的部分就单列，不需要把整盒写成同料规格。',clear),
      customer('d5-boxing-two','笨钩档口 · 张旋','guild',['sleeve-belt','parts'],102,'上一批太宽，今天有短带优先。贵过摆架基础我就次日再来。',clear),
      customer('d5-night-school','小弦 · 接了旧球单','locals',['overalls-ball'],93,'球袋可以翻着拿，里面的号码牌不要跟球一起卖。'),
      customer('d5-late-page','闻禾 · 近处读片','outpost',['low-power-reader','utility'],140,'原来借卡后只需要看盖章字，不能要一件把邻桌全照亮的。',clear),
      customer('d5-low','边角值班桌','locals',['utility','novelty'],54,'额头那一格真不用太亮。预算写纸上，别走超额。'),
    ],
    followup:[
      sale('roller-cage','小咸第一次告诉学徒，左短托可以单拆。他不再逼大家先领同规格的整盒。'),
      rep('guild',2,'雍宁提前留了一枚可信的商会挂签，余料会比街边散件便宜一点，但你仍自己挑。'),
    ],
  },
  {
    id:'shop-06-quiet-shelf',title:'06 · 夜档开两条线',rent:34,
    brief:'你可以继续按平价供夜班；也可以给商会装一批相近的规格；还可以收集仍未做过翻修的物证。林迟说，「不需要全都替我」，最先临时紧的还是库位。',
    demand:{utility:9,parts:-6,archive:9,novelty:8},
    offers:[
      offer('d6-shelf','solid-shelf','林迟 · 回执台拆格',48,{faction:'locals'}),
      offer('d6-blanket','blanket-box','单位旧物柜 · 票夹堂',54,{faction:'locals'}),
      offer('d6-archive-fob','archive-fob','秦白 · 去齿见证样模',63,{faction:'outpost'}),
      offer('d6-stand','neutral-stabilizer','雍宁 · 两孔架分批',53,{faction:'guild',requiresRep:2,note:'有连贯小订单记录才给原借签一起看。'}),
      offer('d6-wood','muted-block','老鲲 · 静音角脚',29),
    ],
    customers:[
      customer('d6-keep-door','徐白 · 匿名见证窗口','outpost',['archive-fob','archive'],145,'旧空模可以保留，活动钥形不得混进来。',original),
      customer('d6-need-shelf','老孙 · 到站纸回单','locals',['solid-shelf','utility'],112,'要么在箱面标最大能摆几件，要么别让人从外形猜。',{minValue:72}),
      customer('d6-locals-box','汀阿姨 · 轮渡夜班','locals',['blanket-box','utility'],121,'若只修外盒，内衬来处仍要写在签收栏。',clear),
      customer('d6-guild-joint','雍宁 · 留二号','guild',['parts'],105,'夜班商货换班。这档预算不争到旷工，接同规格就够。',clear),
      customer('d6-novelty-watch','唐遥 · 练声台','locals',['muted-block','novelty'],92,'只想留静，不想记哪个按过。'),
    ],
    followup:[
      rep('outpost',2,'档房愿开小窗口：有来源的两页能一起出示，缺一页就标未核。'),
      rep('guild',2,'商会肯按新一档预算谈窄孔货，交接品仍由你自己择时和验料。'),
      rep('locals',2,'街坊夜班把公用搁架列为缺件。可继续清早营业，不用承诺三天的固定班。'),
    ],
  },
  {
    id:'shop-07-inside-out',title:'07 · 正面和反面都有人站过',rent:37,
    brief:'第七码头涂改路线片进柜，片上有两边均存在的旧线。商人给整件出高价；出示单却只对其中一面准展。便宜拿了，摆上去也未必值。',
    demand:{utility:-6,parts:4,archive:23,novelty:-5},
    offers:[
      offer('d7-route','route-glass','无名送件·窄窗',53,{note:'未取得另一面授权；见证柜与售卖展示不是一回事。'}),
      offer('d7-seal-fragment','blue-indicator','祁澄 · 照片上那根针',60,{faction:'outpost'}),
      offer('d7-forge','valve-dial','货站旧柜务员·陆栖',46,{faction:'guild'}),
      offer('d7-frog','fizz-frog','老鲲 · 可重复试泡',51),
    ],
    customers:[
      customer('d7-archive-raw','蒋迟 · 收藏票窗','outpost',['blue-indicator','archive'],151,'原针位能匹配照与单。有缺失只能记存在，不录身份。',original),
      customer('d7-diagram','何栈 · 展陈图工','locals',['route-glass','archive'],152,'旧图带着双面清楚授权送过来才收。清洗不会把另一面变成你的。',clear),
      customer('d7-bypass-plate','顾秤 · 机台实物讲堂','guild',['valve-dial','parts'],109,'可以买退出的空盘，不得作有权限的表。',clear),
      customer('d7-relieved','雍棠 · 教学桌','locals',['fizz-frog','novelty'],104,'找非打烊用的玩具，愿意接受旧成色。'),
    ],
    audit:inspect('audit-d7-window','出处隔窗核查',6,true),
    followup:[
      sale('archive-fob','秦白看完展签回来纠正了时间，展签要记「我们谁都没替那位持钥人做过授权」。'),
      rep('outpost',3,'档房留下一份匿名流程简章，授权只核用途，不取你的真钱或账户。'),
    ],
  },
  {
    id:'shop-08-rainy-load',title:'08 · 雨里只剩近路',rent:34,
    brief:'远端货车改了班次：今天新配件少，低档器具反而有人愿意加钱。当铺也要处理旧清单，卖完再买新货不总是最快。',
    demand:{utility:16,parts:10,archive:-13,novelty:0},
    offers:[
      offer('d8-vent','day-vent','徐白 · 低档试通风',55,{faction:'locals'}),
      offer('d8-timer','short-meeting','老鲲 · 归零一响',43),
      offer('d8-soft-pad','paddle-gasket','阿契 · 压箱胶',36,{faction:'guild'}),
      offer('d8-clipboard','tide-blank','何栈 · 对照露点',52,{faction:'outpost',requiresRep:2}),
    ],
    customers:[
      customer('d8-vent-need','雍棠 · 返潮工棚','locals',['day-vent','cushion-lamp','utility'],133,'雨里不一定要最大风。验过且高档能稳一点会更好。',{requiresEvidence:'clear',minValue:78}),
      customer('d8-gasket-older','小咸 · 不追加长预算','guild',['paddle-gasket','parts'],105,'残一点可以，讲清哪条不算正常寿命。',clear),
      customer('d8-marks','闻禾 · 两段凉场','outpost',['tide-blank','archive'],122,'今天只是来认旧图，若没有授权原件就不收复写押签。',original),
      customer('d8-timer-cash','茶台两人组','locals',['short-meeting','novelty'],112,'这个讨论不会拖一晚，没有省下一小时，也想聊得清楚些。'),
    ],
    followup:[
      held('route-glass','七码头旧路线片的入库凭据还在。若仍未处理，保留待核比擦掉一面的线再摆出去更清楚。'),
      sale('used-cable-case','雍宁上一批没带错索盒，实测十六段可用。其余留给练手的人，不作别人迟到的借口。'),
    ],
  },
  {
    id:'shop-09-late-warrant',title:'09 · 出去一份，回来三联',rent:38,
    brief:'前一天供货增加后，进价下降。但档房约你看一次整册移交，买家的出价仍看清醒的来路，和老鲲说只剩最后一件并没有关系。',
    demand:{utility:-8,parts:-3,archive:20,novelty:12},
    offers:[
      offer('d9-film','quiet-film','闻禾 · 保存未录的一秒',67,{faction:'outpost'}),
      offer('d9-public','safety-counter','秦白 · 值班牌退架',59,{faction:'locals'}),
      offer('d9-foam','empty-refill','老鲲 · 亮边空杯',29),
      offer('d9-cold','cold-baffle','边边货手 · 蓝焊痕',43,{note:'缺原工位签，先入待查，不要把磨光当清权。'}),
    ],
    customers:[
      customer('d9-archive-loud','秋阑 · 安静片','outpost',['quiet-film','archive'],163,'不接受覆盖空秒的新配音，也不拿所有买家的录音做人誉。',original),
      customer('d9-late-number','秦白 · 外班等候灯','locals',['safety-counter','utility'],144,'可见号板、不显示谁领东西。保价含一格空挡，也不要求装机。',clear),
      customer('d9-stall-foam','门口凉茶摊·言芥','locals',['empty-refill','novelty'],86,'要空杯的视觉玩笑。挂签上记还要实际倒水。'),
      customer('d9-no-baffle','阿契 · 教具胶托','guild',['parts'],106,'只有确认出处的器具才给你收据；磨了东西不能变出供货证明。',clear),
    ],
    followup:[
      sale('blue-indicator','档房核对第三张旧照片，出来的人不愿说找哪一位。他只补了原针没当天拆这一件事。'),
      rep('outpost',3,'航史的夜场开始了，当初一张愿意列了来处的纸谈成三个馆内小标号。'),
    ],
  },
  {
    id:'shop-10-hallway-vote',title:'10 · 出门前先挑亮哪一侧',rent:39,
    brief:'会客室在选由哪一档开始迎人。街坊只要一盏候座灯，商会等轻架，老鲲的纸盆又在门边一亮一灭。把不同柜区分开，顺路的人才看得懂。',
    demand:{utility:15,parts:7,archive:4,novelty:-8},
    offers:[
      offer('d10-seat','seat-warmer','余格 · 候窗垫料',43,{faction:'locals'}),
      offer('d10-stand','neutral-stabilizer','雍宁 · 右孔均衡台',57,{faction:'guild',requiresRep:2}),
      offer('d10-fern','paper-fern','老鲲 · 照影纸叶',51),
      offer('d10-fob','archive-fob','秦白 · 见证轮重排',64,{faction:'outpost'}),
    ],
    customers:[
      customer('d10-local-chair','林迟 · 会客台边','locals',['seat-warmer','cushion-lamp','utility'],132,'两班人都能坐的时候，一盏低灯比一张人名单更有用。',clear),
      customer('d10-lot','雍宁 · 空架批次','guild',['neutral-stabilizer','brass-rail','parts'],144,'同规格打单能提价，下一批仍检查件数，不靠上一张章。',{...clear,minValue:70}),
      customer('d10-night-sign','秦白 · 只问规矩的两位','outpost',['archive-fob','archive'],151,'要保留双纹，不准改成正式开锁。',original),
      customer('d10-warm-wall','壁橱座 · 老孙','locals',['paper-fern','novelty'],104,'台灯对面放个纸盆：它会陪你看路，不会决定是谁回场。'),
    ],
    followup:[
      sale('day-vent','工棚第一次整晚用了低档通风，有人在账上补一句：不是风开得越大越耐用。'),
      rep('locals',3,'夜班群里有人主动替别人签了借椅，不再把缺人当要增加租金的借口。'),
    ],
  },
  {
    id:'shop-11-tally',
    title:'11 · 送检时不要把两栏擦成一栏',rent:42,
    brief:'半月前的检查表有两个栏：「仍要核」和「可流转」。老柜曾用一条斜线通填。今天的买家带着眼镜，也带着愿意回去复核的时间。',
    demand:{utility:-11,parts:10,archive:21,novelty:3},
    offers:[
      offer('d11-silt','silt-plate','沿窗的拉货人 · 留盐牌',54,{note:'特殊押签没完整，不急着摆，可以留待核。'}),
      offer('d11-lamp','cushion-lamp','唐遥 · 低背灯再一盏',56,{faction:'locals'}),
      offer('d11-ticket','folding-docket','孟河 · 双层回条重贴纸',61,{faction:'outpost'}),
      offer('d11-roller','roller-cage','小咸 · 轮托力尺',32,{faction:'guild'}),
      offer('d11-stamp','waiting-mark','老鲲 · 旧章改刻',38),
    ],
    customers:[
      customer('d11-retained','罗闸 · 找旧号','outpost',['folding-docket','blue-indicator','archive'],151,'若只见过册封、不见过货，说明写出来；不要把留盐牌混进口述。',original),
      customer('d11-care-light','余格 · 真正在夜里用的人','locals',['cushion-lamp','utility'],121,'灯座不会晃，背面还保留一块暗，才有用。',{...clear,minValue:80}),
      customer('d11-trim','小咸 · 已有两枚轮','guild',['roller-cage','sleeve-belt','parts'],110,'不出零件全价给没查过的托，但愿接一只清楚的。',clear),
      customer('d11-retro','三岔路练习台','guild',['waiting-mark','novelty'],89,'玻璃后的坏章也能教人问理由，候选预算就这么多。'),
    ],
    audit:inspect('audit-d11-retirement','两栏收货单复核',8,true),
    followup:[
      held('cold-baffle','青蓝焊片如果还暂放旧柜，你可以等工位的人核再谈。出售权限已被谁签过，须查活档。'),
      sale('quiet-film','档案站没有给完整一秒配字。大家照说明播放，空白保留。'),
    ],
  },
  {
    id:'shop-12-rent-curve',
    title:'12 · 停靠通知和租约不是一张纸',rent:38,
    brief:'一份排班改期通知压着本次租约。做不动的大型维修先停，把确认来路的小件摆到入口。挂在仓里没接过价，也不必为了见现金就接高风险订单。',
    demand:{utility:5,parts:-10,archive:-6,novelty:15},
    offers:[
      offer('d12-belt','sleeve-belt','工班半休 · 小件回笼',27,{faction:'guild'}),
      offer('d12-warm','tea-kettle','林迟 · 公共备用壶',43,{faction:'locals'}),
      offer('d12-timer','short-meeting','老鲲 · 不用续时',39),
      offer('d12-bell','slow-bell','屈南 · 上夜摊铃托',35),
      offer('d12-reader','low-power-reader','祁澄 · 有现货的读片组',55,{faction:'outpost'}),
    ],
    customers:[
      customer('d12-day-school','小弦 · 把会缩小','locals',['short-meeting','novelty'],108,'响铃以后先问还有没有要紧的，不让钟判对方迟到。'),
      customer('d12-solid-goods','汀阿姨 · 返茶位','locals',['tea-kettle','utility'],107,'只买说明清楚的旧壶。预算写明，摆回柜就是候下一班。',clear),
      customer('d12-last-reader','徐白 · 午夜看单','outpost',['low-power-reader','utility'],144,'原台挤，不订大型读卡；若只剩半边亮而字清，也能看。',clear),
      customer('d12-small-run','新工位学徒 · 九初','guild',['sleeve-belt','parts'],92,'今天只是练位，旧带若短可各试一班。',clear),
    ],
    followup:[
      sale('waiting-mark','老章刻进练习室的收据角。旧的退件笔记被翻出来，大家先学圈一格要改的地方。'),
    ],
  },
  {
    id:'shop-13-later-receipt',
    title:'13 · 晚半拍的再访',rent:42,
    brief:'人没有都在同一刻回来。小咸找买走的滑道尺寸，唐遥只想确认备灯说明仍在。曾从你这儿顺利交易过的人，手上有可供验证的需求，不一定先付最高价。',
    demand:{utility:12,parts:14,archive:1,novelty:-4},
    offers:[
      offer('d13-wheel','handcart','小咸 · 二号轮箱',53,{faction:'guild'}),
      offer('d13-double-rail','brass-rail','雍宁 · 兼容训练箱',33,{faction:'guild',requiresRep:2}),
      offer('d13-gate','safety-counter','秦白 · 改排位以前的样',61,{faction:'locals'}),
      offer('d13-token','brass-token','孟河 · 对侧旧号钩',49,{faction:'outpost'}),
      offer('d13-moku','muted-block','老鲲 · 护脚试按',32),
    ],
    customers:[
      customer('d13-same-rail','雍宁 · 带同一料号','guild',['brass-rail','handcart','parts'],155,'愿为能与旧规格对齐的返单加价。不借已售物名交单。',{...clear,requiresRep:3}),
      customer('d13-std','小咸 · 托架后柜','guild',['parts'],112,'如果高规格满盒没人能做，我更愿带走一件后来能用的散件。',clear),
      customer('d13-display','何栈 · 公开取号规则','locals',['safety-counter','utility'],151,'号和名字不要跟着亮。在意字符全不全，不在意开了几小时。',{...clear,minValue:101}),
      customer('d13-signs-side','档房靠窗人·施阑','outpost',['brass-token','archive'],112,'同号不一定同侧，只收保留不同漆面的一对。',original),
      customer('d13-muku-smoke','练字室三人组','locals',['muted-block','novelty'],83,'不想知道谁累计了多少字，只想要最轻的那一声。'),
    ],
    followup:[
      sale('brass-rail','雍宁把两节原青铜座装进样板箱，别人看到旧漆才知道左边用了两次回档。'),
      rep('guild',3,'商会愿出比上批高的熟客预算，普通回收单仍有供货入口。'),
    ],
  },
  {
    id:'shop-14-signed-window',
    title:'14 · 当晚的检查从自己柜开始',rent:44,
    brief:'档房开收经过核查的小器件，而不是来替你清仓。你能给明价、明确上架许可和未核件不同的处理位置。导片或只缺一栏的小票，尤其不能当成全套。',
    demand:{utility:-12,parts:6,archive:24,novelty:-4},
    offers:[
      offer('d14-route-corroboration','route-glass','无名订袋 · 这回着急',46,{note:'便宜仍缺有效原主出示，不用急着贴价。'}),
      offer('d14-tide','tide-blank','何栈 · 旧空栏完整板',55,{faction:'outpost'}),
      offer('d14-valve','valve-dial','秦白 · 空面界内回笼',41,{faction:'guild'}),
      offer('d14-clip','quiet-film','闻禾 · 第二卷对照',77,{faction:'outpost',requiresRep:2}),
    ],
    customers:[
      customer('d14-historic-dual','秋阑 · 原卡片和纸质同在','outpost',['tide-blank','quiet-film','archive'],172,'高预算只给原态与权限清楚的东西。一件份数不足时我只拿解释。',original),
      customer('d14-parts-safe','雍宁 · 非在用备件组','guild',['valve-dial','parts'],124,'请说现在哪部分可用，不要把白牌戴到真正的闸柜。',clear),
      customer('d14-wind-needs','林迟 · 平常下午','locals',['utility'],112,'我们只找一件平常能用的东西，没买到也不耽误明天再去。',clear),
      customer('d14-window-trimmer','临时话筒管理员','locals',['novelty'],80,'带旧乐开头能说清是哪次演示，没人需要证明锦上添花的那部分。'),
    ],
    audit:inspect('audit-d14-counter','公示柜与待核架分置',8,true),
    followup:[
      held('route-glass','留在待核位的路线片不该当一个可售合规标识。此班不会因为给你更多回报就默认允许转手。'),
      rep('outpost',4,'档房为你开了一册「来路可查」的空格。标明未核，和确认齐全一样是有效处理。'),
    ],
  },
  {
    id:'shop-15-give-and-take',
    title:'15 · 换物回来的不是新货',rent:41,
    brief:'老鲲试着把几件街坊爱笑的摆件放一排，反倒有人想试焊过的料。夜市展对新奇品加价，平价线上不一定愿为笑话多一分钱。',
    demand:{utility:0,parts:-8,archive:-9,novelty:24},
    offers:[
      offer('d15-return-ball','overalls-ball','老鲲 · 队徽旁旧带包',39),
      offer('d15-frog-bag','fizz-frog','小咸 · 可分开的气路',47,{faction:'locals'}),
      offer('d15-weird','thread-ruler','余格 · 练习裁片盒',52,{faction:'guild'}),
      offer('d15-trim','brass-rail','阿契 · 料车路过',37,{faction:'guild'}),
      offer('d15-docket','folding-docket','孟河 · 只转抄本的笔记',56,{faction:'outpost'}),
    ],
    customers:[
      customer('d15-ball-show','小弦 · 个人训练展','locals',['overalls-ball','novelty'],116,'球还是能弹的球。表演不需要复制外面任何人，能解释配重就好。'),
      customer('d15-frog-play','话筒组小布景·陆栖','guild',['fizz-frog','novelty'],138,'只做干泡标示。不想把看客当饮料测试。',clear),
      customer('d15-textile','祁澄 · 留半拍','guild',['thread-ruler','parts'],125,'最想买会响错的抽样用尺，不把它放进正式质检。',clear),
      customer('d15-cabinet','车站休息处·林迟','locals',['utility'],99,'夜市好看归好看，帮我留一只能保暖的普通东西。',clear),
    ],
    followup:[
      sale('fizz-frog','青蛙演示的十二个干泡一个没混进饮料。夜校反馈真正需要的是用途写得清清楚楚。'),
      sale('overalls-ball','夜校弄清楚它为何总往左跑了。有个学生把俱乐部的配重调正，再把旧牌还给原主。'),
    ],
  },
  {
    id:'shop-16-plain-light',
    title:'16 · 灯照柜，不照取件人的脸',rent:43,
    brief:'夜市以后旁窗重新开门。买家预算彼此不同，有人真需要一件可靠器具，也有人只愿出一定的银换那本可核的故事，不要用一个涨幅覆盖整家店。',
    demand:{utility:18,parts:-5,archive:7,novelty:-2},
    offers:[
      offer('d16-shade','cushion-lamp','唐遥 · 新旧灯并跑',55,{faction:'locals'}),
      offer('d16-vent','day-vent','林迟 · 休息棚低档',57,{faction:'locals'}),
      offer('d16-shelf','solid-shelf','徐白 · 未盖人名的档',52,{faction:'outpost'}),
      offer('d16-blue','blue-indicator','祁澄 · 不复刻原时针',61,{faction:'outpost'}),
      offer('d16-paper','paper-fern','老鲲 · 靠墙提示',43),
    ],
    customers:[
      customer('d16-quiet-corner','余格 · 休息位主人','locals',['cushion-lamp','day-vent','utility'],147,'档次是动作可用，不是照亮更多别人桌上的东西。',{...clear,minValue:85}),
      customer('d16-shelf-ready','林迟 · 接待总台','locals',['solid-shelf','utility'],140,'小架哪格稳写明就行。高处最急，余额还要留给另一只手。',clear),
      customer('d16-original-source','秋阑 · 旧针展','outpost',['blue-indicator','archive'],151,'能认状态与来源再拿着走；不因更亮而增登记完整性。',original),
      customer('d16-warn-paper','小咸 · 摸黑工位样桌','guild',['paper-fern','novelty'],102,'我只看感光对比用途。请确认那不是识别人脸的东西。'),
    ],
    followup:[
      sale('cushion-lamp','唐遥说那一半终于没有被灯修成一片亮，后来坐那里的人不用说明自己为什么要背光。'),
      rep('locals',4,'夜班临时凳从借用架挪到常驻位。不计每个人坐几分钟，也不从这家店扣明天的草签。'),
    ],
  },
  {
    id:'shop-17-three-counters',
    title:'17 · 三摊共用一道门',rent:45,
    brief:'商会按件争车辆位置，档房要原态，街坊要实用。三方都有明确预算和品类倾向，有时折一点现银是为了保住慢慢做的渠道。下一次供货仍会让你有选择。',
    demand:{utility:3,parts:16,archive:13,novelty:1},
    offers:[
      offer('d17-copper','copper-meter','阿契 · 右脚旧修签',47,{faction:'guild'}),
      offer('d17-safety','safety-counter','秦白 · 号板样机',64,{faction:'locals'}),
      offer('d17-tide','tide-blank','何栈 · 授权浅字停板',59,{faction:'outpost'}),
      offer('d17-stabilizer','neutral-stabilizer','雍宁 · 渠道回货',50,{faction:'guild',requiresRep:3}),
      offer('d17-gasket','paddle-gasket','街坊 · 小件平价',34,{faction:'locals'}),
    ],
    customers:[
      customer('d17-guild-big','雍宁 · 合批计划桌','guild',['neutral-stabilizer','copper-meter','parts'],166,'有上一轮清晰的处置历史才给这一档价格，仍要查检修来路。',{...clear,requiresRep:3}),
      customer('d17-guild-mid','陆栖 · 末尾半箱','guild',['parts'],115,'小预算买一件，原先排到批量名单也不影响这口价。',clear),
      customer('d17-local-screen','街坊接待柜','locals',['safety-counter','utility'],155,'够用的老号板，不接外网，不记哪号来过。',clear),
      customer('d17-end-archive','秋阑 · 留最后一格','outpost',['tide-blank','archive'],153,'先看授权，没损过浅字保原样优先。',original),
      customer('d17-early','老鲲 · 看热闹空位','locals',['novelty'],93,'只买好明白的一件，别让夜市为了解释一件货扯出第三块牌。'),
    ],
    followup:[
      rep('guild',4,'雍宁说今天愿以同样兼容规格谈后续批次。不写保量合约，没合适货可以收回。'),
      rep('outpost',4,'档房愿把留档窗口开得更久。你有更多时间把每条来历查清，不需要错过一次就删档。'),
      rep('locals',4,'街坊合作社的回单不只是促销，提前说哪件搁坏了他们自己会绕过去。'),
    ],
  },
  {
    id:'shop-18-our-next-window',
    title:'18 · 旧柜不回档，窗开到以后',rent:43,
    brief:'今晚没有期限逼你赶着卖最后一件。调账时，低价供给的、核清留下的和按标准交过的都不是同一种进步。旧库存与约定保留，之后仍可选不同夜班继续经营。',
    demand:{utility:5,parts:4,archive:9,novelty:10},
    offers:[
      offer('d18-kettle','tea-kettle','林迟 · 夜车仍有一锅水',48,{faction:'locals'}),
      offer('d18-archive-fob','archive-fob','秦白 · 永远空的一格',62,{faction:'outpost'}),
      offer('d18-compass','valve-dial','雍宁 · 道具结样箱',43,{faction:'guild'}),
      offer('d18-bell','slow-bell','老鲲 · 不判成交的铃',37),
      offer('d18-cup','empty-refill','屈南 · 今天还得自己倒',34),
    ],
    customers:[
      customer('d18-finals-local','林迟和汀阿姨 · 两张不同用途的单','locals',['tea-kettle','utility'],132,'拿的是以前能用来热茶的，不收替谁照明的未来承诺。',clear),
      customer('d18-finals-guild','雍宁 · 标过位的样架','guild',['valve-dial','parts'],126,'原来预算一箱。今天只收那一件准确标了不能工作的空盘。',clear),
      customer('d18-finals-archives','秋阑 · 公示回看窗','outpost',['archive-fob','archive'],163,'只复核公告与更正，家里那件东西谁领了不跟柜上的公开规矩一起写。',original),
      customer('d18-cup-joke','老孙 · 大方付一回空杯钱','locals',['slow-bell','empty-refill','novelty'],105,'我买一件要自己倒水或者要自己等的仪器，不求让它替我拿主意。'),
    ],
    followup:[
      sale('archive-fob','第一次双班见证的规则被写成册，旧真钥没有进任何摊位。'),
      rep('locals',4,'夜班人决定在门口留下普通备用椅。不常来的人下次到店也能坐。'),
      rep('guild',4,'商会送来不限定件数的下一季报价纸，批不齐照样有散单可接。'),
      rep('outpost',4,'档房收下最后一面光路简图，按当事人保留授权归档。你还可以继续来问。'),
    ],
  },
]);

export const SHOP_CATALOG=Object.freeze({items:SHOP_ITEMS,days:SHOP_DAYS});




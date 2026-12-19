// Authored independently for Border Pawn. All items, organisations and currency are fictional.
const offer=(item,ask,supplier)=>({item,ask,supplier});
const buyer=(item,budget,name,faction='locals',preserve=false)=>({item,budget,name,faction,preserve});
const alternative=(id,title,detail,{cash=0,parts=0,rep=null,need,consume=false,supply,callback}={})=>
  ({id,title,detail,cash,parts,rep,need,consume,supply,callback});
const chapter=(title,brief,rent,demand,offers,customers,decision,audit=null)=>
  ({title,brief,rent,demand,offers,customers,decision,audit});
const archive=(item,budget,name)=>buyer(item,budget,name,'outpost',true);
const works=(item,budget,name)=>buyer(item,budget,name,'guild');
const P=(f,n=1)=>[f,n];
const lodge=(id,title,detail,cash,supply,callback)=>alternative(id,title,detail,{cash:-cash,supply,callback});
const hand=(id,title,detail,need,cash,rep,callback)=>alternative(id,title,detail,{need,consume:true,cash,rep,callback});
export const SEQUEL_CHAPTERS=Object.freeze([
 chapter('刻在背面的归还日','关了十八次门以后，柜台背板的铅字重新露出来。第七码头临时借柜，街坊要看的是谁肯把归还日写上去，不是谁替所有人把旧账抹掉。',41,{utility:12,archive:16},[
   offer('tea-kettle',42,'旧车站 · 待撤水具'),offer('folding-docket',50,'邵宁 · 归还副联'),
 ],[buyer('tea-kettle',126,'任荻 · 北棚巡夜'),archive('folding-docket',145,'朱澜 · 次日卷宗')],[
   hand('lend-kettle','把一把核清旧壶留给临时借柜','交件离库，管理窗现结 68 银；比议价出售少赚，能换取街坊回执。','tea-kettle',68,P('locals',2),'借柜把旧壶洗净才挂出来，下一位用完也愿意抄一张归还日。'),
   lodge('glass-reminder','分摊 7 银租一块玻璃告示','添一笔来自保全柜的合法钟件货源；其余今日买家不变。',7,offer('pocket-clock',30,'归还窗 · 当班告示'),'玻璃告示上保留空白日期。下一个人没交件也没有被写错名字。'),
 ]),
 chapter('诗集不用开大灯','撤走舞会之后，隔窗工程只剩两个螺扣。一束光能照清字和台阶，却不必照到玻璃里面的脸。小书摊想知道是灯坏，还是原来就这样。',44,{utility:22,novelty:8},[
   offer('cushion-lamp',55,'侯旗 · 棚窗检修'),offer('paper-fern',48,'梅如 · 展台出清'),
 ],[buyer('cushion-lamp',134,'迭纸社 · 石末'),works('paper-fern',113,'凉摊戏院 · 窗景组')],[
   alternative('hold-half-light','留一盏核清暖座灯做示范','不卖、不耗件，只在具物时设站标。未卖之前你可用它验证下一班的后续。',{need:'cushion-lamp',rep:P('locals'),'callback':'隔窗灯还在后架时，石末会回来看原来的暗位。'}),
   lodge('open-cable','借秤架 8 银接第二份货单','今班开放零件批次，方便不想囤灯的柜主转去工坊。',8,offer('used-cable-case',51,'大架场 · 正式清点'),'秤架撤下前，档案站抄了一份实际可用配件记录。'),
 ]),
 chapter('前往返舱的扶手','临时借柜的路原本只有一层斜坡。把手装在哪里决定谁能双手端着货，不只关乎一张架子的成色。摆上去的旧钩不要算作通过实际荷重检验。',46,{parts:27,utility:1},[
   offer('brass-rail',34,'连畔 · 末班折轨'),offer('handcart',46,'袁升 · 清点推车'),
 ],[works('brass-rail',113,'涂尺队 · 俞承'),buyer('handcart',136,'候舱合作社 · 徐善')],[
   hand('ramp-rail','交一副核清导轨给扶手组','导轨从库存移走，换 64 银和商会声望；不以合格荷重证出售。','brass-rail',64,P('guild',2),'扶手在向外拐的最后一段留出一只手的宽度。接壁的人知道下一班得站在哪儿。'),
   lodge('reserve-foot','开小车修补摊位','付 8 银，新增一份胶条供货，可留库存做后续加工。',8,offer('paddle-gasket',30,'榫架摊 · 有签退料'),'小车直接推到街边修，两条旧胶带只换最薄那一截。'),
 ],{id:'sequel-ramp',title:'活动位查验',strict:false,threshold:8}),
 chapter('白纸上要留下积水','档案站看见一张压平的潮汛小板，起初打算擦干净。沿线三间小摊却坚持保留水退时留下的颜色，免得下一次打开同一道窗。',46,{archive:25,utility:-4},[
   offer('tide-blank',52,'范彩 · 潮汛试记'),
   offer('ticket-fold',55,'吕小衡 · 更改单袋'),
 ],[archive('tide-blank',156,'档案站 · 迟雨'),archive('ticket-fold',149,'点位记录组 · 纪远')],[
   alternative('keep-tide','保存核清潮汛小板原态','只给保全章，保留库存；加工过的不算原样。',{need:'tide-blank',rep:P('outpost',2),callback:'迟雨不问谁先量到水，只把色差和当时的排气方向写在脚注。'}),
   lodge('spare-docket','支出 8 银借代柜保存册页','另开一份有编号的港务回条；不影响原著录。',8,offer('folding-docket',45,'代柜库 · 退出册页'),'下一班来问合约的人也能查见册页放在哪。'),
 ]),
 chapter('顺路送的空仪表','回旅店的尽头多了一个传达口。柏桥提议把行李票和检修件分板挂，却不肯把空仪表写成可带压工作的备用件。所幸两种用途都有愿意付钱的人。',49,{parts:20,archive:7},[
   offer('valve-dial',42,'柏桥 · 挂钩退料'),offer('blue-indicator',56,'卷帘巡查 · 俞承'),
 ],[works('valve-dial',131,'分板修理 · 段菱'),archive('blue-indicator',163,'陈晰 · 现场记录镜')],[
   hand('open-indicator','把核清的空仪表交作教学件','空仪表依法折作示范牌，取补偿 73 银；商会下次会回话。','valve-dial',73,P('guild',2),'段菱在教学板结尾补了一句：空表只看，不可通电。'),
   lodge('staging-props','先租一个安全示范架','付 6 银，新增停用计时器的可验货单。',6,offer('short-meeting',36,'宣传廊 · 完整托架'),'三间摊没人为了争第一张示范图拆坏好货。'),
 ]),
 chapter('锣停了就听见驳船','一阵促销把新来的运工堵在斜梯口。深夜的旧物不需要抢，可以让预留格空着等真正需要的人，也可以多卖一批有凭据的好货。',50,{novelty:24,utility:13},[
   offer('slow-bell',38,'顾婶 · 锣棚去件'),offer('blanket-box',57,'柯着 · 仓门内衬'),
 ],[buyer('slow-bell',114,'通讯班 · 柴灵'),buyer('blanket-box',146,'驳船餐厅 · 于棠')],[
   hand('donate-bell','送一枚核清撮合铃证明留位','成交离库，合作社折 64 银；优先照顾夜工订单。','slow-bell',64,P('locals',2),'锣停后驳声比以往近，迟到的人看见留位线没有被挪走。'),
   lodge('sew-blanket','补交 9 银旧匣运费','新增已登记来源的脚边暖垫，另一买家仍收保温匣。',9,offer('seat-warmer',40,'驳船边 · 回封旧垫'),'合作社只保之前没拆开的箱，不把钱花到不明来的外壳。'),
 ],{id:'sequel-bell',title:'坡口账货交叉抽查',strict:true,threshold:10}),
 chapter('过夜的人只换一次锁签','见证窗口一场沿线安置没有彻底结束。没有真实开锁权的空模可以拿来教人填写交接，但不能顶一把总钥匙。',51,{archive:34,parts:4},[
   offer('archive-fob',58,'谷澄 · 空模拆签'),offer('roller-cage',36,'两班栈场 · 余架'),
 ],[archive('archive-fob',176,'江纾 · 开窗学习桌'),works('roller-cage',102,'周仕 · 轻货组')],[
   hand('witness-key','交核清见证空模给教学桌','移走一件、存补偿 98 银；留一条档案站记录。','archive-fob',98,P('outpost',2),'江纾让学员自己做空白记录。窗锁的真实领用人资料留在原处。'),
   lodge('source-rail','替余架批次垫 7 银','获得一笔导轨备料报价；不强求购买。',7,offer('brass-rail',35,'周仕 · 附归还副联'),'一笔小的垫款留下了回执，下一次取货不用复述认识谁。'),
 ]),
 chapter('调度员不认净似新的零件','调度棚收了太多同批新外皮的货，接驳的时候反而不容易认出哪一箱。两孔均衡架有一只不同色的环，说明来源比补掉颜色更重要。',52,{parts:32,utility:5},[
   offer('neutral-stabilizer',50,'冯未 · 退养机'),offer('day-vent',49,'早岸 · 旧送风'),
 ],[works('neutral-stabilizer',158,'架面巡查 · 费成'),buyer('day-vent',139,'路兮 · 走线窗')],
 [
   alternative('stabilizer-loan','暂留核清均衡架采样','需持有已核清的均衡架；不移走物件，保留之后的出售自由。',{need:'neutral-stabilizer',rep:P('guild',2),callback:'费成留了一份颜色差图，下一班不必换掉能作凭据的环。'}),
   lodge('lot-cover','替夜货补 8 银批次清点费','新增一份限宽带选择，便于继续低成本经营。',8,offer('sleeve-belt',28,'两班栈场 · 留层'),'夜班第一次自己分了零件，不用所有人等到白天。'),
 ]),
 chapter('遗失两个停靠点的短片','一道画面缺掉一秒，只剩两次停靠的低灯。档案窗口不想补字幕，你可以拿原片去交换另一笔独家货，也可以据实交给夜站。',54,{archive:39,novelty:4},[
   offer('quiet-film',61,'卞沫 · 缺帧排练'),offer('empty-refill',34,'水桌角 · 空杯边'),
 ],[archive('quiet-film',181,'藏灯片库 · 贾简'),buyer('empty-refill',99,'放映廊 · 备场摊')],[
   hand('preserve-film','把经核清的排练片交到夜站','片离库，夜站补 109 银，留下原来的缺帧记录。','quiet-film',109,P('outpost',2),'他们第一次播放没有字幕的版本。中途没找到的人也不必从片名猜出处。'),
   lodge('lamp-deposit','付 10 银接片库灯件运单','去旧用品线，不动档案件。',10,offer('cushion-lamp',43,'藏灯片库 · 备片照明'),'片库用旧灯照库号，不再照借人的名字。'),
 ],{id:'sequel-film',title:'原貌卷宗核查',strict:true,threshold:11}),
 chapter('楼梯间从来没有说要亮','夜旅摊灯罩走偏后，亮了半个窗，邻床反倒看不到门槛。街坊这回不抽象讨论“改善”，先把另一盏灯带来作真比较。',54,{utility:35,novelty:6},[
   offer('seat-warmer',36,'零点廊 · 坐架旧件'),offer('pocket-clock',42,'晚茶段 · 余几分'),
 ],[buyer('seat-warmer',116,'零点廊 · 贾秀'),buyer('pocket-clock',108,'归程台 · 阿芽')],[
   hand('warm-stop','交核清候位暖垫给零点廊','实际出库，领 66 银补贴；该件不可同时卖给台前买家。','seat-warmer',66,P('locals',2),'留到降温以后的人第一次愿意说哪怕只垫一块也好。'),
   lodge('two-windows','支出 6 银备双面货签','新增一份晚车壶，不更改原有挂钟订单。',6,offer('tea-kettle',39,'双窗摊 · 清早借柜'),'两面货签一边记出库号、一边记修整，没人把它当成实名签到。'),
 ]),
 chapter('把三朵苔藓种到纸上','育苗棚送来假盆栽，不会发芽却能做日光实验。清账桌想买可以演示明暗的旧物，不要将设备的结果替真苗写上去。',55,{novelty:33,archive:5},[
   offer('paper-fern',45,'树间摊 · 遮光号'),offer('muted-block',34,'囤声柜 · 清过的脚垫'),
 ],[buyer('paper-fern',134,'小植档案 · 郑楼'),works('muted-block',106,'平毡组 · 京秀')],[
   hand('class-fern','送核清假盆栽给夜学采光组','离库并领 74 银，不会增加任何真实苗产量。','paper-fern',74,P('locals',2),'渠上的夜学把所有“长得很好”改成可复试的一行结果。'),
   lodge('ruler-trade','付临柜工钱 9 银换实物货单','新增一把会为歪边鼓掌的校布尺，有选择地进货。',9,offer('thread-ruler',52,'量布角 · 值守退样'),'试种结果分开记录以后，量布角的课堂也不再只给最好看的样本留位置。'),
 ]),
 chapter('听见声音不等于拿到同意','领收货的人在回放里停顿太久，柜主说那是风机。不想把记录拼到现场人口里，可以就事说事，仍能卖出去风筒和潮汛小板。',57,{utility:21,archive:16},[
   offer('day-vent',48,'练习车间 · 季风末端'),offer('folding-docket',58,'旧借舱 · 收章窗'),
 ],[buyer('day-vent',148,'试吹窗口 · 米玉'),archive('folding-docket',157,'二次转交 · 水塔组')],[
   alternative('vent-hold','保留风筒供复验','库存需有已核清、原貌的通风筒；不扣件，不记营收。',{need:'day-vent',rep:P('outpost',2),callback:'复验的人自己在末端拿纸条，不再用旁人的一秒沉默当书面授权。'}),
   lodge('vent-alternative','出 9 银让旧棚补一张号牌单','新增门口号牌，代表另一条有据可查的出货线。',9,offer('safety-counter',60,'调台棚 · 已退零号'),'搬旧棚的人读两遍退号牌，也不必把整个名单交给台前。'),
 ],{id:'sequel-consent',title:'交接签字复核',strict:true,threshold:12}),
 chapter('按修好后来卖，不按新货来卖','有人打磨边框后把所有旧铭牌揭掉，也有人直接交回复原物说明。档案站没有照单全收，愿意认出示范台的病角，却不买被洗掉的旧来源。',58,{parts:28,archive:16},[
   offer('copper-meter',46,'负荷教具 · 旧柜账'),offer('blue-indicator',60,'留痕匣 · 连坐收据'),
 ],[works('copper-meter',142,'带灯校准台 · 郎旗'),archive('blue-indicator',179,'另一张透片 · 方兜')],[
   hand('meter-educate','交核清校傍块做示范','该块离库，档务支付 72 银并为保留来源记一笔。','copper-meter',72,P('outpost',2),'名单写的是维修前后的说明，而不是涂过的合格印。'),
   lodge('maintenance-rack','备维修货签与仓位','支付 11 银，增一组均衡架供应，也可不接。',11,offer('neutral-stabilizer',47,'清点架 · 自由收货'),'两组维修位没有强制排成一个工位的人情账。'),
 ]),
 chapter('先问这单给谁回执','有人来买一张太干净的旅行图。他告诉你可以把旧章剪下来换下一张空白票。这班的两份档件都有原址，修改号还要留，不必为白纸抬价。',58,{archive:42,utility:-2},[
   offer('ticket-fold',55,'未署名档厨 · 原联格'),offer('brass-token',46,'轮候口 · 换批牌'),
 ],[archive('ticket-fold',175,'号册看卷人 · 梅绍'),archive('brass-token',141,'旧铺面 · 取件笺')],[
   hand('ticket-return','把核清旧号册转给取件笺档','离库收 83 银；负责留空栏的人给一条声望记录。','ticket-fold',83,P('outpost',2),'档厨把下一本册送到原窗口，没再把颠倒的一格裁掉。'),
   lodge('empty-seat','先付 7 银让杂件回笺齐全','开一件已退出使用的老号次牌备库。',7,offer('safety-counter',57,'旧铺面 · 已撤栏'),'没人再为了先排一单抢对方的号，空位自己等到了归来的人。'),
 ],{id:'sequel-receipt',title:'归笺章现场核验',strict:false,threshold:8}),
 chapter('把门槛摆到没有轮子的那边','修理段最先拿来的是两只完好的胶条，少了可以架稳推车的地位。有人攒银继续开分店，也有人宁愿为低位柜台失去一笔更贵订单。',59,{parts:26,utility:27},[
   offer('paddle-gasket',38,'边沿箱 · 不补贴料'),offer('handcart',48,'头班门口 · 后移两寸'),
 ],[works('paddle-gasket',128,'窗下工位 · 荷瑛'),buyer('handcart',150,'低位柜 · 韩一')],[
   hand('handcart-low','转交核清推车给低位柜','离库现结 77 银，街坊记住这笔。','handcart',77,P('locals',2),'低位柜临时装的坡道对轮子更友好，排在后面的也能推着走。'),
   lodge('lower-shelf','支出 10 银拉一件小搁架报价','未来可把货移到分店周转，也可依旧自行处理。',10,offer('solid-shelf',44,'下层窗 · 闭柜后换位'),'换位从外街一直做到内窗，没让某位柜主一人承担所有运费。'),
 ]),
 chapter('满柜不一定算好生意','清点榜换了版，计的是有回复的簿页，不是柜里一共摆了多少件。这里仍能卖修好的零件，也能收一路找回原主的旧档。门口留一格是不坏的选择。',60,{parts:31,archive:23},[
   offer('used-cable-case',57,'洪浅 · 旧货分支'),offer('archive-fob',59,'张瑜 · 窗框不在'),
 ],[works('used-cable-case',172,'仓口维修 · 庞可'),archive('archive-fob',183,'旧借窗口 · 宁总')],[
   hand('label-cables','给仓口维修一盒已核清短索','离库换 104 银和商会声望；不冒称能对每个端口。','used-cable-case',104,P('guild',2),'一张写得慢的签被留到了最后，因为那份风箱确实用到了其中两枚短索。'),
   lodge('late-market','替撤站台付 8 银最后一趟运费','增一批无上色的双向导轨供货。',8,offer('brass-rail',33,'洪浅 · 回线备用'),'最后一趟不一定开得成；把可正常归还的那部分搬完也算一班。'),
 ]),
 chapter('港尾的净水远一点','雨在下游，净水运输要过两个不一样的转角。我们不把无色说成已达标，也不把已经报废的旧水具带回生活用线。等候棚今天问的是照明和热能。',62,{utility:39,novelty:7},[
   offer('blanket-box',56,'回水道 · 鉴成签'),offer('cushion-lamp',47,'两拐窗 · 晚检灯'),
 ],[buyer('blanket-box',161,'干柜台 · 小瓷'),buyer('cushion-lamp',151,'棚下温台 · 罗妙')],[
   alternative('lodge-blanket','留下核清保温匣避潮','持有核清匣才可记入协作。保留原料，不强制出货。',{need:'blanket-box',rep:P('locals',2),callback:'用完的匣回到后架晾干，留下了第二次借用的余地。'}),
   lodge('last-water','支付 10 银让水道带门口号次牌','新增一件明确组成的柜台货，并非净水检测工具。',10,offer('safety-counter',56,'回水道 · 已撤编号'),'检测窗外的号次牌有效，多推一箱也不用把水和杂物混着记。'),
 ],{id:'sequel-tail',title:'终站仓货与安置记录并查',strict:true,threshold:13}),
 chapter('档案窗今天仍然亮','第七码头的三块招牌看上去都旧，但每一块都有自己的归还方式。可以办最后一笔协作收货，也可以不动仓里的货，关柜后继续作为普通商家做生意。',62,{archive:33,parts:22,utility:16},[
   offer('folding-docket',53,'寄回末页 · 封袋口'),offer('solid-shelf',44,'归还小工组 · 终班架'),
 ],[archive('folding-docket',172,'录下空白的人 · 档案窗'),buyer('solid-shelf',142,'临时借柜 · 最后一格')],[
   hand('keep-window','把一张核清港务回条留下','交件后结 94 银，档案窗持续营业的收据入账；独立主店产权不变。','folding-docket',94,P('outpost',2),'柜主没给那一格写名字。下一轮经营还是自己的铺子和老库存。'),
   alternative('carry-on','保留库存，记下来日再开','不改变余额、库存、产权或主结局。',{callback:'油布叠了一层又一层，第二天可以继续吃一口风。'}),
 ]),
]);

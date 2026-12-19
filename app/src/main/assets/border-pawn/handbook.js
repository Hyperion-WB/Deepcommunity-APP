const pages=[
  {type:"cover",title:"当铺手册",kicker:"边境当铺 · 柜中所藏",text:"把手伸向旧物以前，先想清楚你在替谁看它。",stamp:"港务第七街"},
  {type:"toc",title:"目录",kicker:"COUNTER INDEX",text:"普通委托不是单选题。按页翻阅，也可以先找眼前的问题。"},
  {title:"第一班从哪儿开始",kicker:"快速入门 / 柜台与经营",text:"首页柜台是一单一单的委托；想自己定价、开店和跨班周转，从首页点「开店经营」。",list:["经营路线：在「开店经营 → 经营路线」挑一条起步，再用柜台、货架和账簿跑完第一班。","分店：在「港口经营 → 分店柜位」开柜，手动调拨现货，或按类别委派店员。代管不自动进货或出售。","云存档：登录同一账号并选同一账簿；网页看「云存档」，安卓点「云存档」手动同步。离线试玩不连云端。"]},
  {title:"先听来客，再看物件",kicker:"01 / 看货",text:"来客纸条上写是谁来的、要交什么。物件区列出状况、材料和可用的鉴定手段；港口横幅显示现银与库位，估价单上是交易选择。",scene:"shop",steps:["每件通常最多查两处。查损耗有助于估价，查来路有时能让另一位买家愿意接手。","点物件下的鉴定按钮看证据。没查到的内容不会替你揭晓，已经查过的可回看。"],tip:"没有一条线索能代替另一条。先看你更在意价格，还是去处。"},
  {title:"议价不等于必须成交",kicker:"02 / 报价",text:"决定收前先看自己付不付得起，再按当前价格收下，或尝试报价。这里的银钱是游戏里的柜台资金，不与现实货币或菜园金币互通。",steps:["每单通常最多报两次。输入低于要价、付得起的整数，点「按此报价」。","有些折价需要已查证据；压价太狠还会伤到与卖家的关系。拒绝报价不代表这单不能按原价接。","想留现金和库位就「谢绝这笔」。不会为了拒绝一单把游戏锁住。"],tip:"助手也不会替你定价。能承担最坏情况，再考虑要不要买。"},
  {title:"决定给谁，或先放一夜",kicker:"03 / 去处与库房",text:"收下后，再将物件出售给合适的买家、留下珍藏，或放到库房等以后。一旦确定去处，就会写入流水簿。",scene:"docks",list:["买家可能在意信誉，也可能只收能证明来路的物件。没满足的条件会明示。","库房暂存会占库位；「留下珍藏」不继续占临时库位。到柜台空闲时打开库房再处理。","处理旧货也可以影响后续来客，不只有银钱在变。"],tip:"先存不是失败，但柜台还有新货来，记得留一点周转空间。"},
  {title:"留件是一份要兑现的承诺",kicker:"04 / 预约归还",text:"部分案件可答应留件。答应前看清交接条件：会暂占垫资和一个库位，到了约定来客环节，按约交接会收回垫资，再另领固定代管费。",list:["预约不靠现实等待。推进到指定案件即可看到交接回执。","想提前卖掉或收藏已预约物件，库房会再问一次是否违约。只点进选项、再取消，不会违约。","凭约归还和违约会改变关系、后续故事和记在流水里的结果。"],tip:"准备周转时，别把还没收回的垫资算成现银。"},
  {title:"柜台助手只帮你捋思路",kicker:"05 / 助手",text:"每笔委托、每份账簿本地和站内 AI 共最多五条建议。刷新不会重置次数，问完也不影响游戏。",list:["点快捷问题可直接看本地建议，离线也可以。助手不定价、不替你决定，也不会告诉你未鉴定的线索。","站内 AI 能用且你同意时，才发送这一条自填问题；站方校验本单，模型不会收到账簿、线索原文或过往对话。收不到回复不扣本地次数。"],tip:"不用问满五条。你能把想保住的东西讲清楚，就已经够做决定了。"},
  {title:"三份账簿，三个选择",kicker:"06 / 续玩换装",text:"「边境纪事」里可以打开另一份账簿，分别探索不同交易路线。切换不会清除上一份，之后还能继续。",scene:"hall",list:["「像素」和「简洁」共用当前账簿。简洁模式移除插画和动效，保留全部故事、按钮、存档与线索。","登录网页时可使用「云存档」跨浏览器续玩；安卓默认本机存档；登录后可用安卓的「云存档」手动比较和同步。网页离线试玩版、未登录网页仍只存本机。清除应用数据前先确认最新进度已同步到账号。"],tip:"旧账本可按原路线继续，新一卷不是重置旧进度。"},
  {title:"去老鲲杂货摊，先问再买",kicker:"07 / 摊边新货",text:"老鲲摆的是些原创怪货。击打篮球玩偶和奶泡蛙好看归好看，值不值得买，要看证据和去处。",list:["每件只选一种鉴定：问来历能找到失主，试机关能压价。也可以按原价收，或者直接谢绝。","买下后转卖、修复寄售，或还给失主拿人情券。换批后去「回头客」看物件后来的去处。","首页另有「街坊寄卖」；普通来客每次只拿一件新货，按正常柜台规矩鉴定、还价和处置，可随时回主线。摊票、两边银钱和菜园金币互不影响。"],tip:"想拿人情券先问来历，想赚差价先验机关。"},
  {title:"每周同题，回执自己留",kicker:"08 / 摊位同题",text:"北京时间每周一换题。大家拿到同一件货、同样的 120 摊票。比的是怎么处理这件货，不是谁平时攒得多。",list:["做完可查看自己的成绩，不设公开排名，也不用上传故事结局。","想和群友交流，可以手动复制无剧透的挑战回执。分享是自愿的，结算不会替你发消息。","只想逛摊也可以；没参加同题，不影响主线正常推进。"],tip:"怕剧透时，分享挑战回执，不要连同剧情结果一起发。"},
  {title:"今天收的货，明天还在架上",kicker:"经营 / 店里的一天",text:"从首页进入「开店经营」。开店后先看街区行情和来客预算；收下的货会进入同一间店的库房，可以摆上货架并给后来的客人报价。没卖掉的货留到下一班。",list:["先查品相和来路，再决定收价和摆放。证据不足的货会占本金，也可能引来检查。","打烊才结算租金、订单和来客影响，现实时间不扣钱。亏了可以缓一班、收缩库存或补缴，不清档。","先把符合类别、来路核清的货放进展示格，再到「街区 → 经营店招」买一块店招。本班可用一块，能引来一位对应买家；撤掉最后一件符合的货，买家就会离开。"],tip:"店招打烊后失效。扩架、修理台和第二交易渠道在货架页，花的是营运银，不是菜园金币。"},
  {title:"把旧物真正摆上货架",kicker:"经营 / 陈列",text:"在「开店经营 → 货架」，从后架拖一件货到陈列格，或先选货，再选格。物件有不同占地；重叠或越界时不会移动。",list:["点「旋转」可换方向，放下才记入账。用键盘或简洁模式也能选货、旋转并选择位置。","初次放入展示位按参考价挂牌，不扣钱、不成交。挪动保留原标价；调价和报价在下方货单。","整不出空间时可以用「整理货架」重排，或撤一件回后架。货架保存位置，但展示件数限制不变。"],tip:"把短货放边、留一块连续的空位给大件。"},
  {title:"客人回店，不是换一句招呼",kicker:"经营 / 回访簿",text:"打开「开店经营 → 回访簿」启用记录。真正成交后，客人才会带着旧收据回来。三个买主，各有自己的后续订单；旧交易不倒填。",list:["到约定班次再答复，接单不会扣银或预占库存。日期按开店班次，不按现实时间。","核准来路、保留该留的原貌，再把货摆上架向回访买主报价。一般买主买走货，不算交给回访客。","婉拒或过期不会丢掉物件、扣钱或中断经营。达成一笔后，下一次日期和回执会记在簿上。"],tip:"先看买主条件再收货。有些想要的不是更干净，而是原来的样子。"},
  {title:"同一家铺子，可以做三种生意",kicker:"经营 / 三条路线",text:"「开店经营 → 经营路线」选择一条专线。同一本账只登记一次，不改原有资金、库存、租约和事业；想换路线可用另一个存档槽。",list:["拆检回收：核清旧机械的来路，选择拆件当天回款，或精分翻整、隔班交给工长。","水务巡检：先上试台，按结果选标准校验或补校，完成后交给巡检买主。","原貌寄售：货先上架，可按走量价回款；保存原样满两班，才有收藏买家愿意加价。"],tip:"看清专供的买入成本，不必每件都收；柜台普通买卖不受选路影响。"},
  {title:"想做快钱，还是隔班的生意？",kicker:"经营 / 路线成本",text:"拆检和水务工作要用路线设备的余电。打烊开新班才回复余电、取回完工件，不需要在线等。",list:["分拣可以换修理件，精分则吃掉一枚修理件、占一个班次。","需补校的设备比稳定设备多耗资源；没试过不要下工序。","寄售不耗电，但压货会占展示位；撤展会重新算连续陈列班次。","一道成品可直接卖，也可用同一件原物做第二道工序，换专门买主。多耗一班、电量、零件和加工费。"],tip:"赶着交租就先回款，现金充裕才值得压货。"},
  {title:"收拾货架，不把货误卖掉",kicker:"经营 / 批量理货",text:"「货架 → 批量整理」选择已挂牌的货，确认批量重排或撤展。重排只整理已选柜位，不碰其他货；撤展后货仍在仓库。",list:["简洁版也有选择与整理按钮，不必拖动图形。","只有尚未执行下一笔经营操作时才能撤销，恢复原摆放、挂牌价和寄售陈列时间，不撤回交易。"],tip:"撤展不是交易，不会自动卖货或增加库存。"},
  {title:"把生意做出柜台",kicker:"经营 / 港口经营",text:"从「开店经营」点「港口经营」。像素模式可在港口地图上用方向按钮走路，聚焦地图后也能用方向键；简洁模式直接从地点列表出发。出门给路费，只拿到商单；回柜台验货、议价和买入。",list:["第 2 班能去旧轨检修棚。核清滚轮托和青铜导轨，用工坊做走轨托架；留下托架，配旧胶条还能加工成值钱的转运架。每一步都要到下一班交货，不用等真实时间。","分店有自己的客群、库位和日租。调拨前先撤展，货离开主店库位，下一班到店。一家分店每班只收一件；没货时可暂停营业，下一班不再计租。","查验、调拨和售出同记一本账。不开分店也能正常玩，经营银与菜园金币分开。"],tip:"先把想做的原料验清再买。一级成品既能卖，也能留作第二级原料。"},
  {title:"不顺的班次，先留住周转银",kicker:"经营 / 港区变局",text:"在「开店经营 → 柜台」展开「港区变局 · 可选挑战」，确认后两班出现第一条快讯。不重算旧交易，不用菜园金币。",list:["到货断档：可付中转费找回原单、换一张替代单，或照常做别的生意。开单费不是货价，不会替你买下货。","买家反悔：可付加签钱找回预算更低的买家，改找其他人，或留到下班。","同类货压价：低价只在本班生效。可以走定向收货，或者花费用恢复正常行情。","同货双认领：开班选中一件已核后架货。交回原主、交中转担保或保留；担保回款高，复核风险也高。","看「账簿」里的回执；不处理也可打烊，不会偷偷收费。"],tip:"今天有风险，不代表非要接单。先算这趟钱赚不赚得回来。"},
  {title:"总店没库位，也能换个柜台卖",kicker:"经营 / 分店直送",text:"两家已经营业、且目标分店收这类货时，从「港口经营 → 分店柜位」可以把现货直送另一家，不经过总店库位。",list:["运费 6 银，占用一次本班调拨名额，还会占用目的柜位。","翻到下一班才到店，在途不能卖、撤回或再调拨。","确认前显示行情参考价；实际收购按到货时行情，不替你成交，原货号和来路保留。"],tip:"看清目标柜位与运费。今天报价高，不一定值得等一个班次。"},
  {title:"今天的收据，会带来明天的客人",kicker:"经营 / 街坊往来簿",text:"开启港区变局后，在没有变局的班次可以登记「街坊往来簿」。此后某些决定会多出隔班的后续，既有账目不回算。",list:["替代货不是付了开单费就算交情。验清并收下，到打烊仍持有它，供应商才可能回来谈长期供货。","替街坊找了收货人，也要真的交出合适的货。是否成交决定后续来的是专门买主，还是低预算补单。","遇到同货双认领，走中转担保可能延续复核。后续单写明期限、费用和可选择的免费路径。"],tip:"看一下回执和经营预报；行动期限是游戏班次，不是现实时间。"},
  {title:"滤芯可以卖，也可以做下一件货",kicker:"事业 / 组合生产线",text:"第 5 班起进「事业 → 组合生产线」登记设备。车间零件配净水做滤芯；滤芯可单卖，或配耐盐苗做育苗套件。",list:["做滤芯占一路电位、一班；育苗套件占两路电位、两班。看好工位再开工。","中间件投入下道工序后不会留在库里，现有回收、净水和育苗机器仍可独立开工。"],tip:"想快速回款就卖滤芯，周转宽裕再把净水和育苗接到同一条线上。"},
  {title:"让分店替你盯一次补货",kicker:"经营 / 分店代管",text:"在「港口经营」里为营业分店指定一件主店已有的合格货和目标库存。到符合条件的下一班，由分店接收同一件货。",list:["不会购买新货、不会自动出售，也不动你的银钱。依然需要实际库位和当班调拨名额。","计划可以取消；计划里的货不再合规或已经离开库存时，计划不会拿别的货替代。"],tip:"只预留你愿意让另一家店接走的那一件。"},
  {title:"多开一家店，不必再盯每一件货",kicker:"经营 / 店员代管",text:"在「港口经营 → 分店柜位」给已营业的分店委派店员，设置它收的品类与目标库存。例如渡口寄售窗设置「日用品补到 2 件」。",list:["每次开柜检查一次。未达到门槛且有空位时，该分店最多调一件已核清的总店余货；没人营业时不会跑任何操作。","指定单件补货优先；其他分店共用当班发货名额，按轮次调拨。总店保留至少一件可调的同类货，不会占用挂牌、委托或加工货。","在「账簿」看实际到货回执。不花银、不买货、不自动卖货。停止委派不撤回已经到店的货。"],tip:"先委派最常出货的分店，等售出后看下一班是否补上。"},
  {title:"换一台设备，还是同一本账",kicker:"经营 / 云存档",text:"正式站点登录后用「云存档」；同一账号和账簿才能跨设备继续。不再提供存档文件导入或导出。",list:["网页联网后同步；安卓在云存档面板比较两份进度再选保留哪份。","断网时设备先保留尚未同步的进度；恢复联网再核对。系统不会因更新删除旧进度，也不会把游客档偷偷写到账号。","碰到版本冲突请先核对两份账，再确认以哪台设备为准。"],tip:"跨设备前先确认状态是「已同步到账号」。"},
  {title:"第十九班以后，旧账会敲门",kicker:"续章 / 停风之后",text:"第 18 班起，可在「开店经营 → 续章」开始。今天的报价和排班不会重算；下一班才翻到新商单。旧库存、地契和声望继续保留。",list:["先看一次回执再决定怎么回话。修同一件货、补偿来客、另签供货不一定是同一个结果。","开门看新货和买主，打烊推进时间。现实时间不扣租。","不启用续章仍可以继续旧经营循环。已经走到后期的旧账可以从当前班接着玩。"],tip:"旧单有时比新一箱货更能解释为什么有人上门。"},
  {title:"出内港，先看路线和回头货",kicker:"经营 / 外港航线",text:"在「开店经营 → 港口经营」打开外港图。到访新地点后再处理发生的事；路线、供货和出货去处不等于原来四个内港站。",scene:"outer-harbor",list:["像素版可走地图，也可用清单；简洁版保留完整路线和选择。","看清路费、当班可访地点与到访条件，再挑想走的方向。","部分商单要在当地作出选择才会挂来柜台。到访不会自动买下货。"],tip:"看一眼回来以后哪位客人还等着，别空着手来回跑。"},
  {title:"在柜台旁做一门新生意",kicker:"事业 / 登记与进料",text:"打开「开店经营 → 事业」。在「执业登记」选回收技师、水务检验员或育苗师，免费领对应首台设备。职业不能重选，但另外两台设备可以在「隔班机房」另买。",scene:"career-harbor",steps:["回收：买旧料包，开分解台分拣。下一班产出车间零件，可卖或调进修理仓。","供水：买原水，在净水站检定，再过滤已检原水。下一班出净水，可供货或留给育苗。","育苗：以种球和净水投入育苗，两班后长出耐盐苗。没有自己的净水时，也可订已检净水。"],tip:"首台设备免费不等于立即能开工。具体开放班次和费用看机器卡。"},
  {title:"关门前看一眼夜班单",kicker:"事业 / 隔夜排程",text:"确认开工会扣材料和费用，占一路电位。回收和滤水下一班完成，育苗需要两班；都只随游戏班次推进，不用在线等。",list:["开局只有一路电位，第 5 班起可花 78 银开第二路。电位占用时，先让现在这批做完，再排下一批。","盘一下投入、产出和周转银。净水既可用于出货，也能做苗圃下一批的原料。","事业页会给进料、排程和完工状态，营业收支仍在同一本账簿。"],tip:"先走通一条线的销路，再投钱扩产。"},
  {title:"偏门货单，先看它敢不敢落印",kicker:"事业 / 许可与查验",text:"第 5 班起可申请许可。进「职业市场」看对应声望是否达到 3，再看办证费；没许可仍可按件卖给普通买家。",list:["按批向许可方交货能获得收入并提高对应关系。不同许可收不同东西，先看供货卡再决定备哪一批。","第 4 班起，每隔四班会来一份争议案。两处证据可以区分归还或上报；拿不准可以拒绝，拒绝无罚，误报会损口岸关系。","已经买进的争议货可以在「来路复核案台」处理。先撤回主店后架；领的支援费不是原价退货。"],tip:"口碑能开门，不会替货物补上来路。"},
  {title:"封起来，还是赶今晚的暗窗",kicker:"事业 / 高风险选择",text:"登记职业后，来路未核的物件可从货架撤下，在主店用 5 银封存一件。物件仍占库位，不可卖或做原料，下一班才能拆签。",list:["持商会循环标，第 6 班起可把未上架的争议货卖给暗窗。出库后仍有跨班核查记录，也会损口岸关系；不做这类交易照样能买下店。","第 8 班后还能把整备过的档件错标成原貌。界面会列出收入和风险；不欠这笔钱时，按整备品正常出售更稳妥。","来路不明时，也可以核对凭据、交回、拒收或递交争议单。查看「账簿」里的预计复核罚款和日结去向。高风险复核可能暂扣在架争议货，下一班起可付 12 银领回，来路不变。"],tip:"进了封存位不是洗清来路。拆签后仍然要为它选择去向。"},
  {title:"攒够的是店，不只是一袋银",kicker:"事业 / 租约与地契",text:"只有主动登记后，主铺每两班涨 2 银，最多累计加 30 银。没登记的经营档照旧。先付清欠租，再找适合的产权方案。",list:["到「主店产权」选契约：第 9 班起可签「铁柜灯亮」，360 银，无声望门槛；第 10 班起可签「街港共灯」（220 银，街坊供给约和两笔公社供货）或「来路不再沉默」（235 银，口岸检验章和两笔完整复核）。","三条结局只选其一。看清条件、留够周转银，自己确认后才签。","签完仍能继续营业。主铺产权免主店租，分店仍按自己的租约结算。"],tip:"领到地契不等于结账退场，下一班仍可开门。"},
  {title:"夜值新章：一件货，两份说法",kicker:"09 / 五章调查",text:"首页点「夜值新章」。五章按办案顺序解锁，不用等到下周。剧情、偶遇来客和同案各自记账，不动原账簿。",list:["每单先看两处证据，重要的是能追到物件的那一处；认领人只有带得上证据，才可以交货。","先封存再听后来人的证词也行；卖得早能回本，但有些后来人再也见不到这件东西。","先看修理的影响。老买家可能只收原状；救得回来，不等于修得越新越值钱。"],tip:"没查清楚时留一夜；想赚多少、想留下什么，都是你的决定。"},
  {title:"偶遇货单与夜班回收",kicker:"10 / 调查之外",text:"普通来客按账簿自己的顺序轮换，刷新不会换货。想玩就开门，错过不扣钱。",list:["不值钱的旧物可以拆件回收，修理件花在真正需要修的货上。不能换成菜园金币，也不能转卖成现实资产。","本周同案用同货、同起始银钱。旧周案放进档案可补玩；回执不给剧情答案，不会自动发到社区。","左上角可直接回菜园或主页；安卓内置版回到打开当铺的页面。"],tip:"玩家可以比较选择，不用比较钱包。"},
  {title:"把好故事写进自己的委托",kicker:"11 / 内容制作",text:"想自制案件，从本地 Mod 示例改起，可以先检查格式与分支。网站有 Mod 工坊：登录后可提交 JSON 内容包，等管理员审核。安卓离线版仍可查看模板和本机检查。",list:["自制内容不能运行任意脚本、访问私人数据、改正式存档或游戏资金。","管理员或超级管理员审核的是具体修订版。已通过的作品可在独立试玩账簿中启用，修改后须重新送审。"],link:true,tip:"清楚写出不同选择后的后果，比把一个买家写得永远最好更耐玩。"},
  {title:"开柜前最后看一眼",kicker:"12 / 小抄",steps:["读来客、点两处鉴定，决定要价是否值得。","收下后选择出售、珍藏、暂存，或按约留件。","记得看库位和现银，把留件的垫资与利润分开。","完成后去下一位来客，随时回看流水簿。"],tip:"在边境，不是每件旧东西都要卖到最高价。",back:true},
];

const id=x=>document.getElementById(x);
const dialog=id("night-handbook");
if(dialog){
  const stage=id("handbook-stage"), spread=id("handbook-spread");
  const previous=id("handbook-prev"), next=id("handbook-next");
  const narrow=window.matchMedia("(max-width: 660px)");
  const reduced=window.matchMedia("(prefers-reduced-motion: reduce)");
  const el=(tag,text,cls)=>{
    const node=document.createElement(tag);
    if(text)node.textContent=text;
    if(cls)node.className=cls;
    return node;
  };
  function machine(type){
    if(document.body.dataset.mode==="text")return document.createDocumentFragment();
    const glyph={repair:"◈",source:"◧",belt:"↔",test:"◇",sink:"◫"}[type]??"◈";
    const symbol=el("span",glyph,"pawn-book-seal");
    symbol.setAttribute("aria-hidden","true");
    return symbol;
  }
  let page=0;
  let timer, gesture=null, suppressClickUntil=0;
  const scrollPositions=new Map();
  const folio=i=>String(i+1).padStart(2,"0");
  const pageWidth=()=>narrow.matches?1:2;
  function drawPage(i,left){
    const data=pages[i];
    const leaf=el("article",null,"handbook-page "+(left?"is-left":"is-right")+(data.type==="cover"?" handbook-cover":""));
    leaf.dataset.page=String(i+1);
    leaf.tabIndex=0;
    leaf.setAttribute("aria-label","第 "+(i+1)+" 页："+data.title);
    leaf.append(el("p",data.kicker,"handbook-kicker"));
    if(data.type==="cover"){
      const emblem=el("div",null,"handbook-emblem");emblem.append(machine("repair"));leaf.append(emblem);
    }
    leaf.append(el("h3",data.title));
    if(data.text)leaf.append(el("p",data.text));
    if(data.stamp)leaf.append(el("div",data.stamp,"handbook-stamp"));
    if(data.scene)leaf.append(el("div",null,"handbook-scene handbook-scene-"+data.scene));
    if(data.diagram){
      const diagram=el("div",null,"handbook-diagram");
      for(const [index,[kind,name]] of data.diagram.entries()){
        if(index){const arrow=el("i","→");arrow.setAttribute("aria-hidden","true");diagram.append(arrow);}
        const cell=el("span");cell.append(machine(kind),document.createTextNode(name));diagram.append(cell);
      }
      leaf.append(diagram);
    }
    if(data.steps||data.list){
      const list=el(data.steps?"ol":"ul");
      for(const text of data.steps??data.list)list.append(el("li",text));
      leaf.append(list);
    }
    if(data.type==="toc"){
      const toc=el("div",null,"handbook-toc");
      for(let p=2;p<pages.length;p++){
        const option=el("button");
        option.type="button";
        option.append(el("span",pages[p].title),el("span",folio(p)));
        option.onclick=()=>move(p);
        toc.append(option);
      }
      leaf.append(toc);
    }
    if(data.link){
      const a=el("a","打开 Mod 制作指南","handbook-guide");
      a.href="./mod-guide.html";
      leaf.append(a);
    }
    if(data.tip)leaf.append(el("p",data.tip,"handbook-tip"));
    if(data.back){
      const b=el("button","合上手册，回柜台","handbook-guide");
      b.type="button";b.onclick=()=>dialog.close();leaf.append(b);
    }
    leaf.append(el("span",folio(i),"handbook-no"));
    return leaf;
  }
  const visibleLeaves=()=>[...spread.querySelectorAll(':scope > .handbook-page')];
  const rememberScroll=()=>{for(const leaf of visibleLeaves())scrollPositions.set(leaf.dataset.page,leaf.scrollTop);};
  let activeAnim=[];
  const clearAnimation=()=>{
    clearTimeout(timer);timer=undefined;
    const stale=activeAnim;
    activeAnim=[];
    for(const node of stale)node.remove();
  };
  const copyLeaf=(leaf,target)=>{
    const copy=leaf.cloneNode(true);
    copy.tabIndex=-1;
    target.append(copy);
    return ()=>{copy.scrollTop=scrollPositions.get(leaf.dataset.page)??0;};
  };
  function draw(){
    const n=pageWidth(), start=n===1?page:Math.floor(page/n)*n;
    const indices=Array.from({length:n},(_,i)=>start+i).filter(i=>i<pages.length);
    spread.replaceChildren(...indices.map((i,j)=>drawPage(i,j===0)));
    for(const leaf of visibleLeaves())leaf.scrollTop=scrollPositions.get(leaf.dataset.page)??0;
    id("handbook-count").textContent=indices.map(folio).join("–")+" / "+folio(pages.length-1);
    previous.disabled=start===0;
    next.disabled=start+n>=pages.length;
    id("handbook-live").textContent="第 "+indices.map(i=>i+1).join("、")+" 页。"+pages[page].title;
  }
  function move(target,animate=true){
    if(!dialog.open||target<0||target>=pages.length)return;
    const n=pageWidth(), current=page;
    const same=Math.floor(current/n)===Math.floor(target/n);
    if(same){page=target;id("handbook-live").textContent=pages[page].title;return;}
    clearAnimation();
    rememberScroll();
    const old=visibleLeaves();
    const active=document.activeElement;
    const shift=target>current?"is-forward":"is-back";
    page=target;draw();
    if(active && old.some(node=>node.contains(active)))id("handbook-index").focus({preventScroll:true});
    // Only adjacent leaves turn. A jump to a distant chapter lands immediately.
    if(!animate||Math.abs(Math.floor(current/n)-Math.floor(target/n))!==1||
      reduced.matches||document.body.dataset.mode==="text"||!old.length)return;
    const sheet=el("div",null,"handbook-turn "+shift);
    sheet.inert=true;sheet.setAttribute("aria-hidden","true");
    const prior=shift==="is-forward"?old.at(-1):old[0];
    const fresh=visibleLeaves();
    const now=shift==="is-forward"?fresh[0]:fresh[1]??fresh[0];
    const top=el("div",null,"handbook-face");
    const back=el("div",null,"handbook-face reverse");
    const syncCopies=[copyLeaf(prior,top),copyLeaf(now,back)];
    sheet.append(top,back);
    if(n>1&&old.length>1){
      const under=el("div",null,"handbook-ghost "+shift);
      under.inert=true;under.setAttribute("aria-hidden","true");
      syncCopies.push(copyLeaf(shift==="is-forward"?old[0]:old.at(-1),under));
      spread.append(under);activeAnim.push(under);
    }
    spread.append(sheet);activeAnim.push(sheet);
    syncCopies.forEach(sync=>sync());
    const finish=e=>{if((!e||e.target===sheet)&&activeAnim.includes(sheet))clearAnimation();};
    sheet.addEventListener("animationend",finish,{once:true});
    sheet.addEventListener("animationcancel",finish,{once:true});
    timer=setTimeout(finish,560);
  }
  function turn(delta){
    const n=pageWidth(), target=Math.floor(page/n)*n+delta*n;
    move(target);
  }
  id("open-handbook").onclick=()=>{
    if(dialog.open)return;
    clearAnimation();
    dialog.showModal();draw();
    id("handbook-close").focus({preventScroll:true});
  };
  const close=id("handbook-close");
  const closeBook=()=>{
    if(!dialog.open)return;
    rememberScroll();
    clearAnimation();
    gesture=null;suppressClickUntil=0;
    dialog.close();
    id("open-handbook").focus({preventScroll:true});
  };
  close.onclick=closeBook;
  // A touch close immediately after a page swipe must not wait for a synthesized click.
  close.addEventListener("touchend",event=>{
    if(!dialog.open)return;
    event.preventDefault();closeBook();
  },{passive:false});
  dialog.addEventListener("cancel",event=>{event.preventDefault();closeBook();});
  dialog.addEventListener("close",()=>{
    if(dialog.open)return;
    clearAnimation();gesture=null;suppressClickUntil=0;
    id("open-handbook").focus({preventScroll:true});
  });
  previous.onclick=()=>turn(-1);
  next.onclick=()=>turn(1);
  id("handbook-index").onclick=()=>move(1);
  dialog.addEventListener("keydown",event=>{
    if(event.altKey||event.ctrlKey||event.metaKey||event.shiftKey)return;
    const target={ArrowRight:()=>turn(1),ArrowLeft:()=>turn(-1),Home:()=>move(0),End:()=>move(pages.length-1)}[event.key];
    if(target){event.preventDefault();target();}
  });
  narrow.addEventListener("change",()=>{clearAnimation();gesture=null;if(dialog.open){rememberScroll();draw();}});
  new MutationObserver(()=>{
    if(document.body.dataset.mode==="text")clearAnimation();
  }).observe(document.body,{attributes:true,attributeFilter:["data-mode"]});
  reduced.addEventListener("change",clearAnimation);
  stage.addEventListener("pointerdown",e=>{if(e.pointerType==="touch"&&e.isPrimary)gesture={id:e.pointerId,x:e.clientX,y:e.clientY};});
  stage.addEventListener("pointercancel",()=>{gesture=null;});
  stage.addEventListener("pointerup",e=>{
    if(!gesture||gesture.id!==e.pointerId)return;
    const dx=e.clientX-gesture.x,dy=e.clientY-gesture.y;
    gesture=null;
    if(Math.abs(dx)>=45&&Math.abs(dx)>Math.abs(dy)*1.35){
      suppressClickUntil=performance.now()+500;
      turn(dx<0?1:-1);
    }
  });
  stage.addEventListener("click",e=>{if(suppressClickUntil>performance.now()){e.preventDefault();e.stopPropagation();}},true);
}

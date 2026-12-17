package top.deepcommunity.app.ui.expedition

internal data class ExpeditionChapterStory(val title: String, val scene: String)
internal data class ExpeditionBossStory(val look: String, val intro: String, val clear: String)

internal val expeditionChapterStories = mapOf(
    "露天地" to ExpeditionChapterStory("一本湿透的账簿", "旧水车转起来的时候，留种人从轮轴里抽出一本湿账簿。八处交货点，只有菜园盖了章。夹页写着：“大集少一摊也能开，少一条路就开不了。”你装好第一筐菜，打算沿路找找那些没来的人。"),
    "果园" to ExpeditionChapterStory("根下还有一口水", "果园主厨把空篮子倒扣在门边，说今年不用来催货了。霜从灌渠下面爬上来，连老树也冻得弯了腰。树根底下卡着一枚蓝铜水牌，背面刻着河湾渡口。"),
    "河湾" to ExpeditionChapterStory("两岸只差一盏灯", "河湾向导把船拴在石阶上：潮涨时，两岸各只看得见自己的灯。你带来的水牌正好扣上信号杆，但得有人在涨潮后守到第二盏灯亮。"),
    "工坊" to ExpeditionChapterStory("先给夜班盛一碗", "渡船靠岸时，工坊的烟囱只冒出一缕白气。老灶守火人没熄炉，是把最后一捆柴留给还在修水道的人。你先给夜班做饭，再问他们上游缺什么。"),
    "梯田" to ExpeditionChapterStory("石缝里漏的是春水", "工人指给你看：坡顶闸门合不上，上一层攒够水，下一层却见了底。偏偏冰雹跟着上山了。得趁天晴把水分给每一层，不能只抢救最上面那块田。"),
    "苇泽" to ExpeditionChapterStory("把退路让给河", "提灯守夜人让你别急着封堤。苇泽本来就是给涨潮留的地方，两条回水沟被堵住，反倒把水挤回了田里。你们给船留灯，也给河让路。"),
    "夜市" to ExpeditionChapterStory("认领那张空桌", "路重新通了，夜市的灯也亮了，但摊主们谁都不肯占中央那张空桌。那是要给沿路守夜、修渠、运货的人留的。你把账簿摊开，让大家在各自的菜名旁签个字。"),
    "四季大集" to ExpeditionChapterStory("最后一页不记欠账", "大集开张前，拱门下又来了大潮、冰雹和寒夜。八处的人却一个没走。有人护苗，有人接鱼，有人端热汤；你去接最后一段路，把三份交货单一起带回长桌。"),
)

internal val expeditionBossStories = mapOf(
    "root-colossus" to ExpeditionBossStory("青蓝霜枝、琥珀树眼，树根缠着蓝铜水牌。", "霜根不是在拦你，它在护住入冬后最后一口水。先保果树，再沿根找出冻住的灌渠。", "霜融了一道缝。你捡起水牌，树根第一次松开了渡口的那条水。"),
    "river-warden" to ExpeditionBossStory("披靛蓝雨衣的渡守，手提一盏黄灯，脚边卷着潮水。", "渡守说今晚不开船，除非两岸的灯能对出信号。护住水势，也给守夜人留份口粮。", "对岸终于回了一下灯。渡守解开船绳：“工坊还有人没吃晚饭，上船吧。”"),
    "workshop-lampmaster" to ExpeditionBossStory("铜红砖炉长出方手，火光里有一张板着的脸。", "这座老灶只认一件事：夜班的碗没盛满，就不许把货搬出去。寒夜前先稳住补给。", "老灶把最暖的那只碗往你面前推了推。碗底压着一张梯田水闸图。"),
    "terrace-hailkeeper" to ExpeditionBossStory("堆成石兽的灰蓝冰雹，肩上挂着断掉的红绳。", "冰雹在闸口堆成一头石兽，背上还挂着闸门的绳。护住苗，再挑放晴的回合分水。", "石兽从肩头先化开。红绳拴回闸门后，水沿旧沟流向了苇泽。"),
    "marsh-current-king" to ExpeditionBossStory("翡翠色水龙盘成双涡，背鳍夹着芦苇。", "它转一次身，河就倒流一次。看准两波大潮，别只顾着把鱼带走。", "两条回水沟重新通了。水龙散回苇丛，有条载着夜市货箱的船终于漂了过来。"),
    "market-feast" to ExpeditionBossStory("紫红灯罩下的锅灵，顶着热气、勺子和一串小灯。", "锅灵报完第一道菜，又来了整条街的客人。今晚不是比谁先上菜，而是谁都能喝到热的。", "最后一碗送到时，空桌的主人们刚好进街。大家约好明早去四季大集，桌子也带上。"),
    "festival-aurora" to ExpeditionBossStory("金色节庆拱门化作守灵，中心有三枚极光色的晶核。", "拱门不索要贡品。它只等三份交货单都亮起来，才肯把最后一段路交还给乡亲。", "极光照在长桌上。你翻到账簿最后一页划掉“欠”，写上“明年见”。留种人在旁边添了一行：种子已经留好了。"),
)

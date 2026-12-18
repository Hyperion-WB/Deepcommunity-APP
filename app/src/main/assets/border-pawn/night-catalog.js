import {NIGHT_CHAPTERS_A} from "./night-chapters-a.js";
import {NIGHT_CHAPTERS_B,NIGHT_WEEKS} from "./night-chapters-b.js";
import {NIGHT_WARES} from "./night-wares.js";
const q=(id,label,detail,evidence=[],discount=0,revealFor)=>({id,label,detail,evidence,discount,...(revealFor?{revealFor}:{})});
const buyer=(id,name,offer,note,ending,more={})=>({id,name,offer,note,ending,...more});
const owner=(id,name,requires,ending,note)=>({id,name,requires,ending,note,fee:9});
const good=(id,title,seller,opening,name,art,condition,ask,value,clues,buyers,claims,extra={})=>({
  id,title,seller,opening,item:{name,art,condition,ask,value},clues,buyers,claims,...extra
});

const cloud=good("sign-emo","晚点的阵雨","邮差·闻禾","「押一晚。它以前替信筒挡雨，今天反过来淋我。」她把玻璃罩往柜台一放，雨滴偏偏往上走。",
"EMO 乌云","glass","旧罩透雾，阴极线有磨损",41,70,[
  q("bill","比对旧发票","姓名栏写闻禾，字样是『代送』；能确认她交过件，不能确认她是所有人。",["delivery-invoice"]),
  q("pin","拆看铜钉","罩里藏了未经涂改的第三街原始编号；比发票更新的封条压住了正常回流孔。",["cloud-tag"],9),
  q("dry","听玻璃罩回声","二次雨声来自罩扣漏气。单换罩扣可工作，但会带走让档案馆愿意收购的锈斑。",["cloud-leak"],8)
],[
  buyer("decor","寄售花房",59,"收原样坏天气，换新罩就写其他类别。","花房没有把坏天气擦成艳阳，只把那朵云抬到窗边。",{beforeRepair:true}),
  buyer("stages","舞台道具铺",55,"原样可收，修过也收，舞台看实际效果。","舞台买下的是一场向上倒的雨，不是上一任所有人的故事。")
],[
  owner("repair-shop","第三街修理师",["cloud-tag","authorized-shop"],"你把乌云和抄单一并交还。修理师给闻禾留下一张新的交接单；下回她只需签一次名。","旧编号与后来出具的签收授权须同时核对。"),
  owner("postal","邮局夜班窗口",["delivery-invoice","postal-retain"],"邮局把罩子留下等原主，没有从代送者的手里直接转卖。","需要邮局另外确认代保管，不凭一页旧发票定所有权。")
],{repair:{label:"更换罩扣",parts:1,delta:-12,detail:"回流停止了，罩扣也不再是旧的。花房不再收；普通道具商按另一类展件出价。"},
holdEnding:"你把它封在透光格。发票没有判定所有权，最后写的是「再查一份原单」。"});
const claimant=good("sign-emo-revisit","两个人都叫得出编号","第三街修理师·祁澄","闻禾说她送过，祁澄说她修过。谁能拿回乌云，要看这张新工单标的是『返还』还是『代领』。",
"乌云的对号夹","ticket","两联并排，押章共用但授权分开",29,49,[
 q("requisition","梳理同号工单","左联是修理交接，右联另有原主授权，第三街修理师亲领；可以更新封存乌云的凭证。",["shop-slip"],0,{sceneId:"sign-emo",evidence:["authorized-shop"]}),
 q("retention","读邮局新签的回条","邮局可代保管未联系上的旧物，但不是所有者。这个授权只允许对号后存回邮局。",["postal-slip"],0,{sceneId:"sign-emo",evidence:["postal-retain"]}),
 q("wear","摸夹背的新纸边","翻印夹边会粘墨，按教学件估不能当原夹计价。",[],7)
],[
 buyer("school","夜校证据课",39,"只收夹子示例，不代替任何一项授权。","夜校把双方各自能证明的事写成两栏。")
],[],{requires:{sceneId:"sign-emo",outcome:"hold"},passEnding:"旧云还在，你可以照核过的证物继续分配它。工单纸夹留给原来的窗口。"});
const mic=good("sign-quiet-mic","沉默的三秒","音响师·何栈","拿来的话筒会在每段话之前静音三秒。何栈说坏了，街口剧社却问你能不能别急着修。",
"沉默是金麦克风","radio","拾音正常，定时静音是手接电路",57,94,[
 q("caps","拆一下滤网","拾音头没损坏，是有人主动接了一枚三秒定时簧。",["three-second"],11),
 q("program","看旧场记","剧社在第一次报幕时故意留空三秒，底款能和定时簧配合。",["stage-cue"]),
 q("rewire","试挪一次电线","普通线一通就能救回即时发声；原定时簧不可逆拆除。",["solder"],5)
],[
 buyer("radio","街头广播台",76,"普通即开即用的话筒比较实用。","广播台买来播天气；现在每个人开口都立刻听见。"),
 buyer("theatre","七街剧社",103,"恰恰为了原样三秒静音，修掉就不收。","剧社演到开场时一个字没说，七街也安静了三秒。",{beforeRepair:true,requires:["three-second","stage-cue"]})
],[],{repair:{label:"改成即时拾音",parts:1,delta:8,detail:"普通买家多出八银，剧社撤单；少的那三秒已经装不回去。"}});
const eraser=good("sign-undo","不能擦得太干净","报摊学徒·小咸","这块橡皮能擦掉字，但从没给人撤回按章签过的消息。老报社反倒看中了附纸上那条没擦净的改稿。",
"撤回键橡皮","ticket","附纸有二次排版痕，橡皮角已干",38,67,[
 q("lines","斜光读残字","两次标题不同，一次把责任写到一个人身上，另一次改成设备问题。留痕比新品值钱。",["draft-layer"]),
 q("crumb","拨开纸边残屑","痕迹来自保留回稿而非故意印旧。清理成色能改善，信息先消失。",["press-time"]),
 q("turn","摸橡皮侧棱","最外侧硬化，练习擦改还行。",[],9)
],[
 buyer("supplies","办公杂货铺",51,"可作练习件。","杂货铺在柜上试了一个无关紧要的错字，别的都不问。"),
 buyer("archive","老报社资料台",76,"只收有可对照的原始改稿。","资料员把第一稿和更正并排存下，觉得撤回更应该留一份自己能查的理由。",{beforeRepair:true,requires:["draft-layer","press-time"]})
],[],{repair:{label:"清洗橡皮与附纸",parts:1,delta:-11,detail:"纸面整洁了，但附纸的覆稿已经不可读；资料台不会收这份空白。"}});
const odd=(id,name,seller,art,ask,example,c,conflict,twist)=>good(id,"第七街零件单",seller,example,name,art,c,ask,ask+25,[
 q("probe","做一次现场试验",conflict,["first-sign"],9),
 q("paper","核对回单背面",twist,["written-proof"]),
 q("hands","问后场修理人","值班人证实它只在展台出过故障，没有用于正式执勤。",["floor-witness"])
],[
 buyer("plain","老街练习柜",ask+11,"按普通物件收，不开权威证明。","练习柜留了一行使用说明，原主人挂的表情签没被当保证书。"),
 buyer("memory","边境公开档柜",ask+28,"要看原样及核过的回单。","档柜把物件按原来用途登记；说明只写看得见的结果，不替别人评判。",{beforeRepair:true,requires:["first-sign","written-proof"]})
],[],{repair:{label:"替换老机关",parts:1,delta:7,detail:"机关更好用，原版展陈途径关闭；普通柜台加七银。"}});
const badge=odd("sign-smell-badge","班味检测胸针","临时班组·余格","badge",47,"「靠近考勤本就亮，靠近窝头就灭。我想问这台仪器，不想问钟点。」","绿窗亮，扣背曾换过","考勤本旁是铁夹，胸针只识别磁性。换本空白铁夹也会亮。","回单上写着装饰品，不能用来判断哪个人工作够不够。");
const mail=odd("sign-no-reply","已读不回邮筒","末班邮员·孟河","tin",62,"「每封信送进去，它都替收件人点头。问题是，它一个字也不替人回。」","旗杆行程短，回条确实是旧纸","旗杆只感知入件，未拔出信封也会替人亮灯。证据只能证明进筒，不能证明已读。","新版通知划了『本人看到』，原规定就没承诺在场。");
const pig=odd("sign-next-time","下次一定存钱罐","老鲲","relay",51,"老鲲把铜币投进去。罐里响一声，又从背后的滑道吐出来。「钱没少，决心已经花了。」","投币槽完好，背部有弹簧缺口","侧摇会从背面回吐。它是教学道具，原先拿来示范保存前后独立的账。","背贴写的是展柜件，不存真实银票。贴纸和弹片可以分别保护。");

export const NIGHT_CATALOG={chapters:[...NIGHT_CHAPTERS_A,...NIGHT_CHAPTERS_B].map((chapter,i)=>{
  const added=[[cloud,claimant],[mic],[eraser],[badge,mail],[pig]][i]??[];
  const scenes=i===0?[cloud,...chapter.scenes.slice(0,2),claimant,...chapter.scenes.slice(2)]:[...added,...chapter.scenes];
  return {...chapter,scenes};
}),wares:NIGHT_WARES,weeks:NIGHT_WEEKS};

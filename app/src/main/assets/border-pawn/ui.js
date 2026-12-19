import {nativePawnSync} from "./android-slot-sync.js";
import {restoreShop} from "./shop-engine.js";
import {NETWORK_STOPS,NETWORK_BRANCHES,NETWORK_RECIPES,NETWORK_ITEMS} from './shop-network-content.js';
import {SHOP_CATALOG} from "./shop-content.js";
import {SHOP_JOBS,SHOP_EVENTS} from "./shop-contracts.js";
import {mountShop} from "./shop-ui.js";
const websitePawnCloud=()=>null;
import {drawNight} from "./night-ui.js";
import {stallPanel} from "./stall.js";
import {ARCS, CASES, GUEST_ARCS, GUEST_CASES} from "./content.js";
import {createGame,restoreGame,currentCase,inspectClue,negotiate,acquire,passCase,dispose,
  acceptRecovery,summary,offerEstimate,buyerOffer,caseAvailability,advanceCase,stash,reservePromise,canRecover,MAX_BARGAINS,MAX_INSPECTIONS,STOCK_LIMIT} from "./engine.js";

const KEY="deepcommunity:android:border-pawn:v1";
const activeShopCatalog={...SHOP_CATALOG,careerEnabled:true,shelfEnabled:true,returningEnabled:true,sequelEnabled:true,jobs:SHOP_JOBS,events:SHOP_EVENTS,network:{stops:NETWORK_STOPS,branches:NETWORK_BRANCHES,recipes:NETWORK_RECIPES,items:NETWORK_ITEMS}};
const ART={watch:0,radio:1,beacon:2,logbook:3,lens:4,battery:5,key:6,tin:7,map:8,token:9,musicbox:10,compass:11,
  lamp:2,relay:5,ticket:3,glass:4,sensor:11,badge:9};
const REPS={locals:"街坊",guild:"商会",outpost:"哨站"};
const guestArtIndex=new Map(["guest-pocket-vest","guest-shrug-dice","guest-blank-ink","guest-cat-pad","guest-clock-out-sign","guest-thursday-bag","guest-grudge-box","guest-thanks-banner","guest-pause-band"].map((id,i)=>[id,i]));
const byId=new Map([...CASES,...GUEST_CASES].map(c=>[c.id,c]));
const bank=(x)=>Number.isFinite(Number(x))?Number(x).toLocaleString("zh-CN"):"—";
const line=(value)=>typeof value==="string"?value:(value?.message??value?.text??"");
const local=(data)=>data && typeof data==="object" && typeof data.state==="object" ? data.state : data;

function mount() {
  const $=id=>document.getElementById(id);
  if(!$("receipt-head"))return;
  const SKIN_KEY=KEY+":presentation";
  let skin="pixel";
  const minimizedMotion=window.matchMedia("(prefers-reduced-motion: reduce)");
  const runningMotion=new Map();
  function quietSurface(node){
    if(node){runningMotion.get(node)?.cancel();runningMotion.delete(node);return;}
    for(const animation of runningMotion.values())animation.cancel();
    runningMotion.clear();
  }
  const honorMotion=()=>{if(minimizedMotion.matches)quietSurface();};
  if(minimizedMotion.addEventListener)minimizedMotion.addEventListener("change",honorMotion);
  else minimizedMotion.addListener?.(honorMotion);
  function revealSurface(node,{x=0,y=6,duration=185,opacity=.77}={}){
    if(!node)return;
    quietSurface(node);
    if(skin!=="pixel"||minimizedMotion.matches||typeof node.animate!=="function")return;
    const anim=node.animate([{opacity,transform:"translate("+x+"px,"+y+"px)"},{opacity:1,transform:"translate(0,0)"}],
      {duration,easing:"cubic-bezier(.22,.68,.28,1)"});
    runningMotion.set(node,anim);
    const done=()=>{if(runningMotion.get(node)===anim)runningMotion.delete(node);};
    anim.addEventListener("finish",done,{once:true});
    anim.addEventListener("cancel",done,{once:true});
  }
  const counterSurface=()=>document.querySelector("main > .shop");
  const revealCounter=direction=>revealSurface(counterSurface(),{x:direction*6,y:3,duration:195});

  try{if(localStorage.getItem(SKIN_KEY)==="text")skin="text";}catch{}
  function applySkin(next,persist=false){
    skin=next==="text"?"text":"pixel";
    document.body.dataset.mode=skin;
    if(skin==="text")quietSurface();
    $("pixel-mode").setAttribute("aria-pressed",String(skin==="pixel"));
    $("text-mode").setAttribute("aria-pressed",String(skin==="text"));
    if(persist)try{localStorage.setItem(SKIN_KEY,skin);}catch{}
  }
  if(location.hash==="#text")skin="text";
  applySkin(skin);
  $("pixel-mode").onclick=()=>applySkin("pixel",true);
  $("text-mode").onclick=()=>applySkin("text",true);
  const mk=(tag,text,classes)=>{
    const n=document.createElement(tag);
    if(text!==undefined&&text!==null)n.textContent=text;
    if(classes)n.className=classes;
    return n;
  };
  const E=(id,text)=>{$(id).textContent=text;};
  const dialog=$("drawer"), drawerContent=$("drawer-content");
  const SLOT_PREF=KEY+":active-slot";
  const cloud=websitePawnCloud(KEY,updateCloudStatus,reloadCloudSlot);
  const gameStorage={
    getItem:key=>nativePawnSync.read(key),
    setItem:(key,value)=>nativePawnSync.write(key,value)
  };
  let guestCounter=false;
  const caseList=()=>guestCounter?GUEST_CASES:CASES;
  const arcs=()=>guestCounter?GUEST_ARCS:ARCS;
  const slotKey=i=>guestCounter?KEY+":guest:"+(i+1):(i===0?KEY:KEY+":slot-"+(i+1));
  let slot=0;
  try {
    const candidate=Number(localStorage.getItem(SLOT_PREF));
    if(Number.isInteger(candidate)&&candidate>=0&&candidate<=2)slot=candidate;
  }catch{}
  let mode="";
  function loadSlot(i){
    try {
      const raw=gameStorage.getItem(slotKey(i));
      if(!raw)return {state:createGame(caseList()),empty:true,warning:""};
      const value=local(restoreGame(raw,caseList()));
      if(value&&typeof value.phase==="string")return {state:value,empty:false,warning:value.restoreWarning??""};
    }catch{}
    return {state:createGame(caseList()),empty:false,warning:"无法读取这份账簿；仅打开不会覆盖旧记录。"};
  }
  const opened=loadSlot(slot);
  let state=opened.state;
  let restoreNote=opened.warning;
  let activeQuote="";
  let openDrawerFor=null;
  let stallView={};
  let nightView={};
  let shopOpen=false,disposeShop=null,counterScroll=0;
  function showShop(hot=false){
    const container=$("shop-room");
    if(!hot&&!shopOpen)counterScroll=window.scrollY;
    quietSurface(counterSurface());
    disposeShop?.();
    shopOpen=true;
    container.hidden=false;
    document.body.classList.add("shop-living-open");
    $("open-shop").setAttribute("aria-expanded","true");
    disposeShop=mountShop({root:container,key:KEY,slot,storage:gameStorage,catalog:activeShopCatalog,onClose:hideShop});
    if(!hot)container.querySelector("h1,h2,[tabindex],button")?.focus({preventScroll:true});
    if(!hot){
      try{window.scrollTo({top:0,behavior:"instant"});}catch{}
      revealSurface(container,{y:8,duration:225});
    }
  }
  function hideShop(){
    quietSurface($("shop-room"));
    disposeShop?.();disposeShop=null;shopOpen=false;$("shop-room").hidden=true;
    document.body.classList.remove("shop-living-open");
    $("open-shop").setAttribute("aria-expanded","false");
    $("open-shop").focus({preventScroll:true});
    try{window.scrollTo({top:counterScroll,behavior:"instant"});}catch{}
    revealCounter(-1);
  }
  $("open-shop").onclick=()=>showShop();
  document.addEventListener("keydown",event=>{
    if(event.key==="Escape"&&shopOpen&&!dialog.open&&!$("night-handbook").open&&!(event.target instanceof HTMLInputElement)&&!(event.target instanceof HTMLTextAreaElement))hideShop();
  });
  const titleOf=c=>c?.object??c?.title??"封存物件";
  const caseNow=()=>currentCase(state,caseList());
  const hasClue=clue=>state.inspected?.includes?.(clue.id)||state.inspected?.includes?.(clue)||state.inspected?.[clue.id]===true;
  const portraitIndex=c=>{
    if(Number.isInteger(c?.portrait)&&c.portrait>=0&&c.portrait<6)return c.portrait;
    if(/修|机械/.test(c?.npc??""))return /姨|婆|女|姐/.test(c.npc)?0:5;
    if(/信|邮|送/.test(c?.npc??""))return 1;
    if(/测|星|研究/.test(c?.npc??""))return 2;
    if(/酒|茶|店|掌柜/.test(c?.npc??""))return 3;
    if(/哨|署|官|海关/.test(c?.npc??""))return 4;
    return c?caseList().indexOf(c)%6:0;
  };
  const setAtlas=(el,index,cols,rows)=>{
    el.style.setProperty("--px",(index%cols)/(cols-1)*100+"%");
    el.style.setProperty("--py",Math.floor(index/cols)/(rows-1)*100+"%");
    el.style.setProperty("--cols",cols);el.style.setProperty("--rows",rows);
  };
  function say(msg,kind="") {
    E("feedback",msg||"");$("feedback").dataset.kind=kind;
  }
  function persist(value) {
    try{gameStorage.setItem(slotKey(slot),JSON.stringify(value));if(!cloud)E("save-state","进度保存在本机浏览器");return true;}
    catch(e){const msg=e?.name==="QuotaExceededError"?"设备存储空间不足，这笔操作没有记账。":(e?.message??"当前设备无法保存，这笔操作没有记账。");E("save-state",msg);say(msg,"warn");return false;}
  }
  function updateCloudStatus(status){
    E("save-state",status.text);
    if(dialog.open&&openDrawerFor==="cloud")draw("cloud");
  }
  function reloadCloudSlot(index){
    if(index!==slot)return;
    const loaded=loadSlot(slot);
    state=loaded.state;restoreNote=loaded.warning;activeQuote="";stallView={};nightView={};
    render();
    if(shopOpen)showShop(true);
    if(dialog.open&&openDrawerFor)draw(openDrawerFor);
  }
  function drawCloud(){
    if(!cloud)return;
    const s=cloud.status;
    drawerRow("账簿 "+(slot+1),s.text);
    drawerRow("哪些会同步","主线、街坊寄卖、杂货摊、夜值和开店经营进度。助手聊天、外观和安卓离线档不上传。");
    const append=(title,act)=>drawerContent.append(button(title,act));
    if(s.kind==="import")append("导入这份本机旧档",()=>void cloud.open(slot,{choice:"import"}));
    if(s.kind==="choose")append("打开账号存档（保留本机旧档）",()=>void cloud.open(slot,{choice:"cloud"}));
    if(s.kind==="conflict")append("备份本机进度并加载云端版本",()=>cloud.chooseRemote(slot));
    if(s.kind==="pending")append("立即同步",()=>void cloud.flush(slot));
    if(!["loading","pending","conflict"].includes(s.kind))append("重新核对账号存档",()=>void cloud.open(slot));
    if(s.kind==="local")drawerRow("未登录","从社区首页正常登录，再进入当铺。未登录时仍可离线玩。");
    append("下载本机备份",()=>{
      try{
        const content=cloud.backup();
        if(!content)return drawerFeedback("没有可下载的当前账号账簿。");
        const url=URL.createObjectURL(new Blob([content],{type:"application/json"}));
        const a=mk("a");a.href=url;a.download="边境当铺-账簿"+(slot+1)+".json";a.click();
        setTimeout(()=>URL.revokeObjectURL(url),2000);
      }catch{drawerFeedback("备份暂时不能下载。原记录仍保留。");}
    });
  }
  function act(fn,...args) {
    const next=fn(state,caseList(),...args);
    if(!next?.ok){
      say(line(next?.message)||"这一步暂时办不了。","warn");
      if(dialog.open)drawerFeedback(line(next?.message)||"这一步暂时办不了。");
      return false;
    }
    if(!persist(next.state))return false;
    const wasCase=caseNow()?.id;
    state=next.state;render();
    if(wasCase!==caseNow()?.id)revealCounter(1);
    const message=line(next.message)||line(state.result?.story)||"账已记下。";
    say(message,state.phase==="result"?"good":"");
    if(dialog.open){draw(openDrawerFor);drawerFeedback(message);}
    return true;
  }
  function drawerFeedback(message) {
    const p=mk("p",message,"drawer-note");
    p.setAttribute("role","status");drawerContent.prepend(p);
  }
  function button(label,handler,opts={}) {
    const b=mk("button",label,opts.secondary?"secondary":undefined);
    b.type="button";b.disabled=Boolean(opts.disabled);
    if(opts.title)b.title=opts.title;
    b.onclick=handler; return b;
  }
  function redemptionAmounts(data) {
    if(data?.action!=="return"||!Number.isFinite(data.repayment)||!Number.isFinite(data.fee))return "";
    return "收回垫资 "+bank(data.repayment)+" 银 · 代管费 "+bank(data.fee)+" 银";
  }
  function resultStory() {
    return line(state.result?.story) || "这笔账已经记在流水簿里。";
  }
  function render() {
    const c=caseNow(), phase=state.phase;
    document.body.dataset.phase=phase;
    const arc=arcs().find(x=>String(x.id)===String(c?.arc))??arcs().at(-1);
    document.body.dataset.arc=String(arc?.id??1);
    const order=c?caseList().indexOf(c)+1:caseList().length;
    E("shift",phase==="end"?"已打烊":arc?.title??"柜台营业");
    E("cash",bank(state.cash));E("capacity",(state.inventory?.length??0)+" / "+STOCK_LIMIT);
    E("ticket",c?"来客 "+String(order).padStart(2,"0")+" / "+String(caseList().length).padStart(2,"0"):"最后一页");
    E("client-name",c?.npc??"卷帘门已落下");
    E("client-role",c?.role??(c?"第七街来客":"今晚的账本"));
    E("pitch",c?.brief??state.ending?.story??"潮声从门缝里漫进来。该把账本收好了。");
    E("need",c?.need??"");
    const relationship=$("customer-facts");relationship.replaceChildren();
    if(c?.title)relationship.append(mk("p","本单 · "+c.title,"factline"));
    if(c && state.rounds>0)relationship.append(mk("p","已还价 "+state.rounds+" / "+MAX_BARGAINS+" 次","factline"));
    if(c?.optional)relationship.append(mk("p","街坊支线 · 可自行决定是否接账","factline"));
    const badge=document.querySelector(".customer-badge");
    badge.classList.toggle("has-portrait",Boolean(c));
    E("client-monogram",c?"":"夜");
    if(c)setAtlas($("client-monogram"),portraitIndex(c),3,2);
    const art=$("item-art"), artIndex=Number.isInteger(c?.art)?c.art:ART[c?.art];
    art.classList.toggle("placeholder",!Number.isInteger(artIndex));
    const guestArt=guestArtIndex.get(c?.id);
    art.classList.toggle("guest-art",Number.isInteger(guestArt));
    if(Number.isInteger(guestArt))setAtlas(art,guestArt,3,3);
    else if(Number.isInteger(artIndex))setAtlas(art,artIndex,4,3);
    art.setAttribute("aria-label",c?titleOf(c)+"的像素画":"空柜台");
    E("item-name",c?titleOf(c):state.ending?.title??"今晚到这里");
    E("item-summary",c?[c.condition,c.material].filter(Boolean).join(" · "):"可以翻阅流水、库房和纪事。");
    E("object-tag",c?phase==="held"?"待去向之物":"柜台收件簿":"打烊");
    $("advisor").hidden=!c||phase==="end";
    E("advisor-compact",c&&phase!=="end"?"本单剩余 "+(ADVICE_LIMIT-readAdvice(advisorSlots()).length)+" / "+ADVICE_LIMIT:"");
    const found=(c?.clues??[]).filter(hasClue);
    E("inspection-count",c?"已查 "+found.length+" / "+Math.min(MAX_INSPECTIONS,c.clues.length):"");
    const tools=$("tools");tools.replaceChildren();
    const clues=$("clues");clues.replaceChildren();
    if(c)for(const clue of c.clues){
      const shown=hasClue(clue);
      const b=button(clue.label,()=>act(inspectClue,clue.id),{disabled:shown||phase!=="intake"||found.length>=MAX_INSPECTIONS,title:shown?"已查看":found.length>=MAX_INSPECTIONS?"鉴定位已用完":"查看鉴定线索"});
      b.dataset.toolDone=String(shown);tools.append(b);
      if(shown){
        const li=mk("li"), names=mk("strong",clue.label);
        li.append(names,document.createTextNode(clue.detail??""));
        clues.append(li);
      }
    }
    const offerVisible=Boolean(c&&phase==="intake"&&!state.accepted&&state.rounds<MAX_BARGAINS);
    $("offer-panel").hidden=!offerVisible;
    const q=c?.id+":"+phase;
    if(activeQuote!==q&&offerVisible){
      $("offer").max=String(Math.max(1,Math.min(c.ask-1,state.cash)));
      $("offer").value=String(Math.max(1,Math.min(c.ask-1,state.cash,Math.floor(c.ask*.95))));
    }
    activeQuote=q;
    E("ask-label",phase==="held"?"入手价":"对方要价");
    E("ask",c?bank(state.price??c.ask)+" 银":"—");
    if(c&&found.length){
      const estimate=offerEstimate(state,c);
      E("estimate-label","试探报价区间");
      E("estimate",bank(estimate.low)+" – "+bank(estimate.high)+" 银");
    }else {E("estimate-label","试探报价区间");E("estimate",c?"待鉴定":"—");}
    E("receipt-head",phase==="held"?"选一条去处":phase==="result"?"本笔已记账":phase==="end"?"今日账已结":"这笔怎么算？");
    E("case-note",phase==="result"?resultStory():phase==="held"?
      "买家的条件和价格不同。可以接手、留存，也可以先锁进库房。":phase==="end"?
      "仍可查看柜中物件和此前的结局。":state.accepted?"对方已接受还价，可按新价格收下。":found.length?"报价区间不是成交保证，压价太狠会伤人情。":"每件最多查 "+MAX_INSPECTIONS+" 处，也可以不接。");
    const actions=$("actions"), compact=$("compact-actions");actions.replaceChildren();compact.replaceChildren();
    if(state.settlements?.length){
      const notes=state.settlements.map(x=>[line(x.story??x.message),redemptionAmounts(x)].filter(Boolean).join(" · ")).filter(Boolean);
      if(notes.length)actions.append(mk("p",notes.join("\n"),"promise-note"));
    }
    if(phase==="intake"&&c?.promise)actions.append(mk("p","这件货可以约定留件。会暂占资金和一个库位，按期交接可收回垫资并领取固定代管费。","promise-note"));
    if(phase==="held"&&c?.promise){
      const due=byId.get(c.promise.due)?.title;
      actions.append(mk("p",[
        c.promise.intro??"这件物件可以预约归还。预约会占用一个库位。",
        due?"约定交接：「"+due+"」":null,
        "留件会暂占一个库位和垫资。按约交接时收回 "+bank(state.price??c.ask)+" 银，另得 "+bank(c.promise.reward??0)+" 银代管费。",
      ].filter(Boolean).join("\n"),"promise-note"));
    }
    const append=(title,fn,opts={})=>{
      actions.append(button(title,fn,opts));
      if(opts.mobile)compact.append(button(opts.mobile,fn,opts));
    };
    if(phase==="intake"&&c){
      if(offerVisible)append("按此报价",()=>{
        const n=$("offer").valueAsNumber;
        if(!Number.isInteger(n)||n<1||n>=c.ask||n>state.cash){say("请给一个低于要价、付得起的整数报价。","warn");return;}
        act(negotiate,n);
      },{secondary:true});
      append("收下 · "+bank(state.price??c.ask)+" 银",()=>act(acquire),{mobile:"收下 "+bank(state.price??c.ask)+" 银",disabled:state.cash<(state.price??c.ask)||state.inventory.length>=STOCK_LIMIT});
      append("谢绝这笔",()=>act(passCase),{secondary:true,mobile:"谢绝"});
      if(canRecover(state,caseList()))append("启用备用周转金",()=>act(acceptRecovery),{secondary:true});
    }else if(phase==="held"&&c){
      for(const buyer of c.buyers??[]){
        const allowed=caseAvailability(state,c,buyer);
        const reason=buyer.clue&&!state.inspected?.includes(buyer.clue)?"证据不足":"信誉未达";
        append(buyer.name+" · "+(allowed?bank(buyerOffer(state,c,buyer))+" 银":reason),()=>act(dispose,buyer.id),{disabled:!allowed,title:allowed?"卖给这个买家":reason});
      }
      if(c.promise)append(c.promise.label??"留给约定的人",()=>act(reservePromise),{secondary:true});
      append("先存入库房",()=>act(stash),{secondary:true,mobile:"存入库房"});
      append("留下珍藏",()=>act(dispose,"keep"),{secondary:true,mobile:"留下珍藏"});
    }else if(phase==="result"){
      append("下一位来客 →",()=>act(advanceCase),{mobile:"下一位来客"});
    }else if(phase==="end"){
      append("翻看边境纪事",()=>openDrawer("chronicle"),{mobile:"边境纪事"});
    }
  }
  function drawerRow(title,body,extra) {
    const section=mk("section",null,"drawer-row");
    section.append(mk("strong",title));
    if(body)section.append(mk("small",body));
    if(extra)section.append(extra);
    drawerContent.append(section);
  }
  let breachPrompt=null;
  function renderVault() {
    const stored=(state.inventory??[]).filter(x=>x.stored);
    const canTrade=["intake","end"].includes(state.phase);
    if(!stored.length)drawerContent.append(mk("p","库房里还没有待决定的东西。收下物品后可先存放，稍后决定去处。","drawer-note"));
    for(const row of stored){
      const sid=typeof row==="string"?row:row.caseId??row.id;
      const c=byId.get(sid);
      if(!c)continue;
      const controls=mk("div",null,"vault-actions");
      if(!canTrade)controls.append(mk("p","先办完当前柜台事项，再处理这件货。","drawer-note"));
      const choose=bid=>{
        if(row.promise){breachPrompt={caseId:c.id,buyerId:bid};draw("vault");document.getElementById("confirm-break-promise")?.focus({preventScroll:true});return;}
        act(dispose,bid,c.id);
      };
      if(row.promise&&breachPrompt?.caseId===c.id){
        const prompt=mk("div",null,"promise-note"), p=mk("p","提前处理会打破「"+row.promise.label+"」，后续来客和关系可能受影响。确认要继续？");
        const choice=mk("div",null,"promise-controls");
        const confirm=button("确认违约并处理",()=>{
          const bid=breachPrompt.buyerId;breachPrompt=null;act(dispose,bid,c.id,true);
        });
        confirm.id="confirm-break-promise";
        choice.append(confirm,button("保留约定",()=>{breachPrompt=null;draw("vault");$("close-drawer").focus({preventScroll:true});},{secondary:true}));
        prompt.append(p,choice);controls.append(prompt);
      }
      for(const buyer of c.buyers??[]){
        const allowed=caseAvailability(state,c,buyer);
        controls.append(button(buyer.name+" · "+bank(buyerOffer(state,c,buyer))+" 银",()=>choose(buyer.id),{disabled:!allowed||!canTrade}));
      }
      controls.append(button("留下珍藏",()=>choose("keep"),{secondary:true,disabled:!canTrade}));
      const due=row.promise?byId.get(row.promise.due)?.title:null;
      const waiting=row.promise?"已有约定："+row.promise.label+(due?"。到「"+due+"」时自动交接。":"。等约定的来客到柜台会自动交接。"):null;
      drawerRow(titleOf(c),[c.condition,c.material,waiting].filter(Boolean).join(" · "),controls);
    }
    const collection=state.collection??state.kept??[];
    if(collection.length){
      drawerRow("珍藏柜","已经选好去处的物件不占临时库位。");
      for(const row of collection){
        const c=byId.get(typeof row==="string"?row:row.caseId??row.id);
        if(c)drawerRow(titleOf(c),c.keepEnding);
      }
    }
  }
  let lastDrawerSignature="";
  function draw(kind,stallFocus){
    const signature=kind==="night"?kind+":"+(nightView.mode??"story")+":"+(nightView.week??"")
      :kind==="stall"?kind+":"+(stallView.view??"wares")+":"+(stallView.active??""):kind;
    const changed=signature!==lastDrawerSignature;
    lastDrawerSignature=signature;
    const scroll=drawerContent.scrollTop;
    drawerContent.replaceChildren();
    const names={ledger:"流水簿",vault:"库房",people:"街坊",chronicle:"边境纪事",intro:"开柜之前",advisor:"柜台助手",stall:"老鲲杂货摊",night:"夜值新章",cloud:"账号存档"};
    E("drawer-title",names[kind]??"柜台抽屉");
    if(kind==="cloud"){drawCloud();}
    else if(kind==="night"){
      drawNight({root:drawerContent,key:KEY,storage:gameStorage,slot,view:nightView,focus:stallFocus,repaint:focus=>draw("night",focus)});
    }else if(kind==="stall"){
      stallPanel({root:drawerContent,slot,key:KEY,storage:gameStorage,previous:stallFocus,current:stallView,
        repaint:focus=>draw("stall",focus),offline:location.hostname==="appassets.androidplatform.net"});
    }else if(kind==="advisor"){renderAdvisor();}
    else if(kind==="intro"){
      for(const [t,b] of [
        ["先看，不急着收","点物件下的鉴定操作，查来路、瑕疵和可能的价值。每件只有两个鉴定位。挑最重要的地方，证据也会影响买家是否收货。"],
        ["出价与交割","可以还价、按柜台价收下，或者谢绝。最多还价两次。收下后再决定卖给谁、留作珍藏或先存库房。"],
        ["库位与人情","钱紧时可以不开这单。买家在乎街坊、商会和哨站信誉，不是所有人每次都愿意买。"],
        ["离线就能玩","交易用本机银钱，与现实货币和菜园金币不互通。进度存当前设备；不要求登录。柜台助手不设定成交价，也不会替你操作。"],
        ["Mod 说明",cloud?"可到网页版 Mod 工坊提交内容包，审核通过后公开。制作指南也可本机校验。":"可以在制作指南里本机校验内容包。"],
      ])drawerRow(t,b);
      const a=mk("a","读 Mod 制作指南 ↗","drawer-link");a.href="./mod-guide.html";drawerContent.append(a);
    }else if(kind==="ledger"){
      const list=[...(state.history??[])].reverse().filter(e=>!["offer","inspect"].includes(e.action??e.type));
      if(!list.length)drawerRow("还没有交易","收下、卖出或谢绝后，流水会记在这里。");
      for(const e of list.slice(0,40)){
        const c=byId.get(e.caseId), action=e.action??e.type, name={sell:"出售",keep:"珍藏",pass:"谢绝",stash:"暂存",store:"暂存",promise:"留件约定",return:"按约归还",breach:"提前处置 · 违约",buy:"收入",recover:"周转金",acquire:"收入"}[action];
        const money=Number.isFinite(e.cashDelta)?(e.cashDelta>=0?"+":"")+bank(e.cashDelta)+" 银":null;
        drawerRow((name??"记账")+" · "+(c?titleOf(c):e.title??"柜台"),[redemptionAmounts(e),money,line(e.story??e.message)].filter(Boolean).join(" · "));
      }
    }else if(kind==="vault")renderVault();
    else if(kind==="people"){
      for(const [key,name] of Object.entries(REPS)){
        const value=state.reputation?.[key]??0;
        drawerRow(name,"信誉 "+bank(value));
      }
      drawerRow("店里现银",bank(state.cash)+" 银。只用于本机当铺，不与菜园金币互通。");
    }else if(kind==="chronicle"){
      drawerRow(guestCounter?"街坊寄卖账簿":"承接账簿","三份账簿分开记。切换不会清除、合并或覆盖另一份进度。寄卖与主线的银钱也分开。");
      const list=mk("div",null,"slot-picker");
      for(let i=0;i<3;i++){
        const exists=(()=>{try{return Boolean(gameStorage.getItem(slotKey(i)));}catch{return false;}})();
        const label="账簿 "+(i+1)+(i===slot?" · 当前":exists?" · 继续":" · 新开");
        const b=button(label,()=>switchSlot(i),{secondary:i!==slot,disabled:i===slot});
        if(i===slot)b.setAttribute("aria-current","true");
        list.append(b);
      }
      drawerContent.append(list);
      const c=caseNow(), current=c?.arc??Infinity;
      const progress=summary(state,caseList());
      if(progress?.finished||state.phase==="end")drawerRow(state.ending?.title??"卷帘已落",[state.ending?.story,"还可以回看流水簿、查看未处理的库中物件。"].filter(Boolean).join("\n"));
      for(const a of arcs()){
        const visible=Number(a.id)<=Number(current) || a.id===current;
        drawerRow(a.title,visible ? a.brief+(Number(a.id)<Number(current)&&a.ending?"\n"+a.ending:"") : "尚未翻到这一页。");
      }
    }
    if(dialog.open){
      drawerContent.scrollTop=changed?0:scroll;
      if(changed)revealSurface(drawerContent,{y:5,duration:175,opacity:.81});
    }
  }
  function switchSlot(i){
    if(!Number.isInteger(i)||i<0||i>2||i===slot)return;
    const loaded=loadSlot(i);
    slot=i;
    stallView={};
    nightView={};
    state=loaded.state;
    try{localStorage.setItem(SLOT_PREF,String(i));}catch{}
    activeQuote="";
    if(cloud)void cloud.open(slot);
    render();draw("chronicle");
    revealCounter(1);
    revealSurface(drawerContent,{y:5,duration:170,opacity:.84});
    const note=loaded.warning||"正在使用账簿 "+(slot+1)+(loaded.empty?"。这是新的一页。":"。其他进度没有变化。");
    say(note,loaded.warning?"warn":"");
    drawerFeedback(note);
    $("close-drawer").focus({preventScroll:true});
  }
  function switchCounter(){
    guestCounter=!guestCounter;
    const loaded=loadSlot(slot);
    state=loaded.state;activeQuote="";
    E("open-guest",guestCounter?"‹ 返回主线柜台":"◫ 街坊寄卖");
    $("open-guest").setAttribute("aria-pressed",String(guestCounter));
    render();
    revealCounter(guestCounter?1:-1);
    say(loaded.warning||(guestCounter?"来到街坊寄卖柜台。进度单独记账，主线未改变。":"回到刚才的主线柜台。"));
  }
  $("open-guest").onclick=switchCounter;
  function openDrawer(kind){
    const opened=dialog.open;
    openDrawerFor=kind;
    if(kind==="stall"||kind==="night")dialog.dataset.layout="browse";
    else delete dialog.dataset.layout;
    draw(kind);
    if(!opened){
      mode=kind;dialog.showModal();
      drawerContent.scrollTop=0;
      revealSurface(dialog,{y:9,duration:210,opacity:.8});
    }
  }
  document.querySelector(".tabs").onclick=e=>{
    const b=e.target.closest("[data-panel]");
    if(b)openDrawer(b.dataset.panel);
  };
  $("open-cloud").hidden=!cloud;
  $("open-cloud").onclick=()=>openDrawer("cloud");
  $("open-night").onclick=()=>openDrawer("night");
  const gameExit=$("game-exit");
  const native=location.hostname==="appassets.androidplatform.net";
  const fromFarm=new URLSearchParams(location.search).get("from")==="farm";
  const exitLabel=native||fromFarm?"返回菜园":"返回主页";
  gameExit.textContent="‹ "+exitLabel;gameExit.setAttribute("aria-label",exitLabel);
  if(location.protocol==="file:"){
    gameExit.setAttribute("href","#counter");
    gameExit.textContent="‹ 返回柜台";gameExit.setAttribute("aria-label","返回柜台");
    gameExit.onclick=e=>{e.preventDefault();dialog.close();if(guestCounter)switchCounter();window.scrollTo(0,0);};
  }else if(!native)gameExit.setAttribute("href",fromFarm?"/?tab=farm":"/");
  $("open-stall").onclick=()=>openDrawer("stall");
  $("advisor").onclick=()=>openDrawer("advisor");
  $("close-drawer").onclick=()=>dialog.close();
  dialog.addEventListener("close",()=>{
    quietSurface(dialog);quietSurface(drawerContent);lastDrawerSignature="";
    const b=mode==="intro"?$("open-handbook"):mode==="advisor"?$("advisor"):mode==="stall"?$("open-stall"):mode==="night"?$("open-night"):mode==="cloud"?$("open-cloud"):document.querySelector('[data-panel="'+mode+'"]');
    b?.focus({preventScroll:true});mode="";openDrawerFor=null;breachPrompt=null;
  });
  const bump=delta=>{
    const value=$("offer").valueAsNumber;
    $("offer").value=String(Math.max(1,Math.min(Number($("offer").max)||Number.MAX_SAFE_INTEGER,Math.floor(Number.isFinite(value)?value+delta:1))));
  };
  $("offer-minus").onclick=()=>bump(-5);
  $("offer-plus").onclick=()=>bump(5);
  const ADVICE_LIMIT=5;
  const adviceSession=new Map();
  const advisorSlots=()=>caseNow()?.id ? KEY+":advisor:"+(slot+1)+":"+caseNow().id : null;
  const topics=[
    ["evidence","先查哪里？"],
    ["quote","怎么考虑出价？"],
    ["destination","怎么选去处？"],
    ["position","我还犹豫怎么办？"],
  ];
  const readAdvice=key=>{
    if(!key)return [];
    try{
      const raw=localStorage.getItem(key), data=raw&&JSON.parse(raw);
      if(Array.isArray(data)){
        const rows=data.filter(x=>x&&x.source==="local"&&typeof x.label==="string"&&typeof x.answer==="string"&&x.answer.length<=600).slice(0,ADVICE_LIMIT);
        const remembered=adviceSession.get(key);
        if(remembered?.length>rows.length)return remembered;
        adviceSession.set(key,rows);return rows;
      }
    }catch{}
    return adviceSession.get(key)??[];
  };
  function appendAdvice(key,label,answer,source){
    if(!key||typeof answer!=="string"||!answer.trim())return false;
    const list=readAdvice(key);
    if(list.length>=ADVICE_LIMIT)return false;
    const next=[...list,{label,answer:answer.trim().slice(0,600),source}];
    adviceSession.set(key,next);
    if(advisorSlots()===key)E("advisor-compact","本单剩余 "+(ADVICE_LIMIT-next.length)+" / "+ADVICE_LIMIT);
    try{localStorage.setItem(key,JSON.stringify(next));}catch{}
    return true;
  }
  function localTip(kind,c,used){
    const known=(c?.clues??[]).filter(hasClue);
    const room=(state.inventory?.length??0)<STOCK_LIMIT;
    if(kind==="evidence"){
      if(state.phase!=="intake")return "这笔已离开鉴定台，不能补查。看回收据里已经留下的证据就好，别把没查的事当事实。";
      if(known.length>=MAX_INSPECTIONS)return "鉴定位已经用完。把已查结果分成「物件状况」和「来路证据」两类，后者可能影响谁愿意接收；未查的就保留不确定。";
      if(known.length===0)return "你只有两个鉴定位。想弄清物件能不能用，优先找有状况提示的检查；想弄清是谁的，就留下一个机会看看来路。没有一条线索能代替另一条。";
      return "已经看过「"+known.map(x=>x.label).join("、")+"」。下一次可以找一种不同类型的证据：如果已查状况，让另一次检查回答来路，反过来也一样。";
    }
    if(kind==="quote"){
      if(state.phase!=="intake")return "入手价已记进账。现在看这笔钱怎么收回来，以及你愿意失去哪一段关系，不用再围着原价转。";
      if(state.accepted)return "对方已经接受你出的价。先看手里还有多少周转，再决定收还是不收，不必为了已经说好的价格勉强接单。";
      if(state.rounds>=MAX_BARGAINS)return "这次已经没有还价机会。能承担原价和不确定的去向再接；想留现金给下一单，谢绝也说得通。";
      return "先问自己：这件货如果暂时卖不掉，我还能不能接下一笔？已查出的损耗可以支持还价，但没有证据的猛压价也可能伤关系。价格由你自己决定。";
    }
    if(kind==="destination"){
      if(state.phase==="held"){
        const visible=(c.buyers??[]).filter(buyer=>caseAvailability(state,c,buyer));
        return visible.length>1?"不只看出价。可以把可选去处按「钱回得快」和「物件能回到谁手上」拆开，再挑你更在乎的一边。":
          visible.length===1?"现在只有一个去处满足条件。不想立刻交出去，也能考虑留下或先放库房，再看后面有没有合适的时候。":
          "暂时没有买家满足条件。留下和暂存都不是失败，只是会占掉不同资源；已有承诺时，先看约期再决定。";
      }
      return "不同买家在意的是不同东西：有人要一件能用的货，有人要能留下的来路。看清柜台上已显示的条件，再想你希望物件归谁。";
    }
    if(kind==="position"){
      if(!room)return "货架已经满了。先在库房看看有没有愿意处理的旧货；有承诺的那件先核对约期。确实不适合接，就把地方留给以后。";
      if(state.phase==="held")return "犹豫时可以先暂存，把决定留到还有线索或心里有数的时候。它会占一个库位，所以下次接单之前先看架子。";
      return used?"不必用完五次建议。把你当前最看重的一项写在心里：现银、人情、还是给旧物找个归处。按这一项做决定就够了。":"助手只给取舍，不给标准答案。处理不了一笔，并不会让这一夜白费；你可以保留资金和机会给下一位客人。";
    }
    return "先检查自己已经知道什么，再决定要不要为还不知道的事冒险。";
  }
  function renderAdvisor(message=""){
    const c=caseNow(), key=advisorSlots(), list=readAdvice(key), remaining=ADVICE_LIMIT-list.length;
    const sub=mk("p","助手只梳理证据和取舍，不给成交价、不透露未查线索，也不会替你操作。","drawer-note");
    drawerContent.append(sub);
    if(!c){drawerRow("没有待办委托","打开一张有效委托后，可以在柜台旁找助手。");return;}
    const meter=mk("div",null,"advisor-meter");
    meter.append(mk("strong",c.title??"当前委托"),mk("span","本账簿 · 剩余 "+remaining+" / "+ADVICE_LIMIT));
    drawerContent.append(meter);
    const prompt=mk("div",null,"advisor-topics");prompt.setAttribute("role","group");prompt.setAttribute("aria-label","快捷建议");
    topics.forEach(([kind,label])=>{
      prompt.append(button(label,()=>{
        if(appendAdvice(key,label,localTip(kind,c,list.length),"local"))renderCurrentAdvice("已收到一次本地建议。");
        else renderCurrentAdvice("这张委托的五次建议已经用完。");
      },{disabled:remaining<=0,secondary:true}));
    });
    drawerContent.append(prompt);
    if(list.length){
      const history=mk("ol",null,"advisor-history");
      history.setAttribute("aria-label","本单已收到的建议");
      for(const row of list){
        const entry=mk("li");
        entry.append(mk("strong",row.label),mk("small","本地建议"),mk("p",row.answer));
        history.append(entry);
      }
      drawerContent.append(history);
    }
    const notice=mk("p",message || (remaining<=0?"这张委托的五次建议已经用完，收货和交易不受影响。":""),"advisor-status");
    notice.setAttribute("role","status");drawerContent.append(notice);
    drawerContent.append(mk("p","安卓内置版仅提供本地建议，不连接站内 AI、不读取账号或联网。","drawer-note"));
  }
  function renderCurrentAdvice(message){
    if(dialog.open&&openDrawerFor==="advisor"){
      drawerContent.replaceChildren();renderAdvisor(message);
      $("close-drawer").focus({preventScroll:true});
    }
  }
  nativePawnSync.mount(KEY,()=>reloadCloudSlot(slot),(target,entries)=>{try{return (!entries.shop||!restoreShop(entries.shop,activeShopCatalog).restoreWarning)&&(!entries.story||!restoreGame(entries.story,CASES).restoreWarning)&&(!entries.guest||!restoreGame(entries.guest,GUEST_CASES).restoreWarning);}catch{return false;}});
  render();
  if(new URLSearchParams(location.search).get("mode")==="shop")showShop();
  if(cloud){
    void cloud.open(slot);
    window.addEventListener("online",()=>void cloud.open(slot));
    window.addEventListener("focus",()=>cloud.refreshAuth());
    window.addEventListener("storage",e=>{if(e.key===null)cloud.refreshAuth();});
  }
  if(restoreNote)say(restoreNote,"warn");
  else if(state.phase==="result")say(resultStory(),"good");
  else say("点物件下方的鉴定操作，看看这笔接不接。");
}

if(typeof document!=="undefined")mount();

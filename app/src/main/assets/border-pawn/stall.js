import {WARES} from "./stall-stock.js";

const catalog=new Map(WARES.map(w=>[w.id,w]));
const DAY=86400000, UTC8=8*3600000, OPEN=120;
export const weekly=(now=Date.now())=>Math.floor((now+UTC8-4*DAY)/(7*DAY));
export const weeklyWare=week=>WARES[((week%WARES.length)+WARES.length)%WARES.length];
const fresh=()=>({silver:OPEN,credits:0,round:0,deals:{},week:null});
const kinds={resale:"转卖",restore:"修复寄售",return:"还给失主",pass:"不收这件"};
export const lineup=round=>WARES.slice(round*3,round*3+3);
const bounded=(n,max)=>Number.isSafeInteger(n)&&n>=0&&n<=max;
const validChoice=(r)=>r&&Object.hasOwn(kinds,r.kind)&&bounded(r.cost,200)&&bounded(r.gain,200)&&bounded(r.round,1000)&&typeof r.asked==="boolean";
export function loadStall(raw){
  const s=fresh();
  try{
    const v=JSON.parse(raw);
    if(!v||!bounded(v.silver,10000)||!bounded(v.credits,1000)||!bounded(v.round,1000))return s;
    Object.assign(s,{silver:v.silver,credits:v.credits,round:v.round});
    for(const w of WARES)if(validChoice(v.deals?.[w.id])&&v.deals[w.id].round<=s.round)s.deals[w.id]=v.deals[w.id];
    if(Number.isSafeInteger(v.week?.id)&&v.week.id>=0&&validChoice(v.week.record))s.week=v.week;
  }catch{}
  return s;
}
export function quote(w,asked,barter){
  return barter?w.trade:asked?w.floor:w.ask;
}
export function outcome(w,kind,asked,barter,round){
  if(!Object.hasOwn(kinds,kind))return null;
  if(kind==="pass")return {kind,cost:0,gain:0,round,asked:Boolean(asked)};
  const cost=quote(w,asked,barter);
  const gain=kind==="resale"?w.buyer:kind==="restore"?(asked?w.buyer+7:Math.max(0,w.buyer-12)):cost+4;
  return {kind,cost,gain,round,asked:Boolean(asked)};
}
export function settle(s,{id,kind,asked=false,barter=false,provenance=false,week=null}){
  const w=catalog.get(id);
  if(!w)return null;
  const weeklyPlay=Number.isSafeInteger(week)&&week>=0;
  if(kind==="return"&&!provenance)return null;
  if(weeklyPlay){
    if(s.week?.id>=week||weeklyWare(week).id!==id||barter||kind==="pass")return null;
  }else if(s.deals[id]||!lineup(s.round).some(x=>x.id===id)||s.round>=Math.ceil(WARES.length/3))return null;
  if(barter&&(!asked||s.credits<1||kind==="pass"))return null;
  const record=outcome(w,kind,asked,barter,s.round);
  if(!record||record.cost>(weeklyPlay?OPEN:s.silver))return null;
  if(weeklyPlay)return {...s,week:{id:week,record}};
  return {...s,silver:s.silver+record.gain-record.cost,credits:s.credits+(kind==="return"?1:0)-(barter?1:0),deals:{...s.deals,[id]:record}};
}
export function rotate(s){
  if(s.round>=Math.ceil(WARES.length/3)||!lineup(s.round).every(w=>s.deals[w.id]))return s;
  return {...s,round:s.round+1};
}
export const due=(s)=>WARES.flatMap(w=>{
  const r=s.deals[w.id];return r&&r.round<s.round?[{w,r}]:[];
});
const signed=n=>(n>=0?"+":"")+n;
export const weekLabel=week=>new Date((week*7+4)*DAY).toISOString().slice(0,10);
export const receipt=(week,r)=>"《边境当铺》同货不同解 · "+weekLabel(week)+" 当周\n我的收支："+signed(r.gain-r.cost)+" 摊票\n同一件货，你会怎么处理？";
function drawMark(head,w,add){
  const sprite={
    "overalls-ball":["..ooo...","..o..o..","..o..o..",".obbbbo.","obbpbbbo","obbpbbbo",".obbbbo.","..oooo.."],
    "fizz-frog":["..oo.o..",".ogoggo.","ogwogwo.","oggooggo","oggggggo",".obbbbo.",".obwbwo.","..oooo.."],
    default:[".oooooo.",".oppbbo.","ooobbooo","obwbbpbo","obbbpwbo","obpbbbbo","obbwbbbo","oooooooo"],
  }[w.id]||[".oooooo.",".oppbbo.","ooobbooo","obwbbpbo","obbbpwbo","obpbbbbo","obbwbbbo","oooooooo"];
  const palette={o:"#283538",b:w.id==="overalls-ball"?"#bd6a42":"#c89858",g:"#58977d",w:"#fff0cb",p:"#7a6472"};
  const host=add(head,"span",null,"stall-mark");
  host.setAttribute("aria-hidden","true");
  if(w.id==="overalls-ball"){host.classList.add("stall-basketball");return;}
  const ns="http:"+"//www.w3.org/2000/svg";
  const svg=document.createElementNS(ns,"svg");svg.setAttribute("viewBox","0 0 8 8");svg.setAttribute("shape-rendering","crispEdges");host.append(svg);
  sprite.forEach((row,y)=>Array.from(row,(ink,x)=>{if(!palette[ink])return;const dot=document.createElementNS(ns,"rect");for(const [key,value] of Object.entries({x,y,width:1,height:1,fill:palette[ink]}))dot.setAttribute(key,value);svg.append(dot);}));
}
const captions=["打烊不退货，裤子除外。","发票抬头写‘真的有用’，金额另议。","原厂封条？我厂就在隔壁。","要带走就带走，别问我为什么不留。","收摊了。昨天的货今天有了新主人。"];
export function stallPanel({root,slot,key,previous,current,repaint,offline=false}){
  const slotKey=key+":stall:"+slot;
  const read=()=>{try{return loadStall(localStorage.getItem(slotKey));}catch{return fresh();}};
  const saved=read(), panel=current.view??"wares", week=weekly();
  const write=next=>{
    try{localStorage.setItem(slotKey,JSON.stringify(next));}
    catch{current.note="设备未能保存，这次没有入账。";repaint();return false;}
    return true;
  };
  const add=(parent,tag,content,cls)=>{const n=document.createElement(tag);if(content)n.textContent=content;if(cls)n.className=cls;parent.append(n);return n;};
  let focusId=0;
  const btn=(parent,label,fn,opts={})=>{
    const b=add(parent,"button",label,opts.primary?"stall-primary":"secondary");
    b.type="button";b.disabled=!!opts.disabled;
    b.dataset.stallFocus=opts.id??String(focusId++);
    if(opts.pressed!==undefined)b.setAttribute("aria-pressed",String(opts.pressed));
    b.onclick=fn;return b;
  };
  const el=add(root,"div",null,"stall-panel");
  const notice=add(el,"p",current.note??"","stall-live");notice.setAttribute("role","status");
  const banner=add(el,"section",null,"stall-banner");
  add(banner,"span","七街流动货柜  /  GEAR & GAGS","micro");
  add(banner,"h3","老鲲的万物摊");add(banner,"p","「"+captions[Math.min(saved.round,4)]+"」");
  add(banner,"p",saved.silver+" 摊票 · "+saved.credits+" 人情券 · 不动主线银钱，也不花菜园金币","stall-wallet");
  const nav=add(el,"div",null,"stall-nav");
  for(const [id,label] of [["wares","今批货"],["after","回头客"],["week","同货不同解"]]){
    btn(nav,label,()=>{Object.assign(current,{view:id,active:null,note:""});repaint("nav-"+id);},{id:"nav-"+id,pressed:id===panel});
  }
  const drawDeal=(w,weeklyPlay)=>{
    const recorded=weeklyPlay?saved.week?.id===week?saved.week.record:null:saved.deals[w.id];
    const card=add(el,"section",null,"stall-card");
    const head=add(card,"div",null,"stall-card-head");
    drawMark(head,w,add);
    const name=add(head,"div");add(name,"span",w.category,"micro");add(name,"h4",w.name);
    if(recorded){
      add(card,"p",kinds[recorded.kind]+" · "+signed(recorded.gain-recorded.cost)+" 摊票","stall-wallet");
      add(card,"p",w[recorded.kind]??"这单没收。之后还能在「回头客」看到去向。");
      return;
    }
    add(card,"p","「"+w.pitch+"」");
    if(current.active!==w.id){
      btn(card,"到柜台谈 · "+w.ask+" 摊票",()=>{Object.assign(current,{active:w.id,asked:null,note:""});repaint("probe-"+w.id);},{id:"open-"+w.id,primary:true});
      return;
    }
    add(card,"p","只能选一个鉴定方向：问来历能帮你找到失主；试机关能压价，也能避免修错。","muted");
    const probes=add(card,"div",null,"stall-actions");
    const choose=(asked)=>{current.asked=asked;repaint("offer-"+w.id);};
    btn(probes,w.question,()=>choose("ask"),{id:"probe-"+w.id,disabled:!!current.asked});
    btn(probes,w.test,()=>choose("test"),{disabled:!!current.asked});
    const tried=current.asked==="test", asked=!!current.asked;
    if(asked)add(card,"p",current.asked==="ask"?w.answer+" 原主线索："+w.origin+"。":w.clue,"stall-clue");
    const cash=weeklyPlay?OPEN:saved.silver;
    const price=quote(w,tried,false);
    const summary=add(card,"p","老鲲开价 "+price+" 摊票"+(tried?"，验货已压价。":"。"),"stall-wallet");
    summary.tabIndex=-1;summary.dataset.stallFocus="offer-"+w.id;
    const finish=(kind,barter=false)=>{
      if(weeklyPlay&&weekly()!==week){current.note="新一期开了，这笔没记账。";repaint("nav-week");return;}
      const next=settle(read(),{id:w.id,kind,asked:barter||tried,barter,provenance:current.asked==="ask",week:weeklyPlay?week:null});
      if(next&&write(next)){Object.assign(current,{note:kinds[kind]+"已经入账。",active:null,asked:null});repaint("nav-"+panel);}
      else if(!next){current.note="货单已变动或摊票不足，没有成交。";repaint("nav-"+panel);}
    };
    for(const [id,label] of [["resale","买下转手"],["restore","买下修复寄售"],["return","买下还给失主"]]){
      const enabled=id!=="return"||current.asked==="ask";
      const row=add(card,"div",null,"stall-option");
      const r=outcome(w,id,tried,false,saved.round);
      const hint=id==="return"&&!enabled?"先问清来历":id==="restore"?"寄售价 "+r.gain:"收回 "+r.gain;
      btn(row,label+" · "+hint,()=>finish(id),{disabled:!enabled||price>cash,primary:enabled});
      if(!weeklyPlay&&enabled&&asked&&saved.credits>0){
        btn(row,"用 1 券抵价 · 付 "+w.trade,()=>finish(id,true),{disabled:w.trade>cash});
      }
    }
    btn(card,"不收这件",()=>{if(weeklyPlay){current.active=null;repaint("open-"+w.id);}else finish("pass");});
  };
  if(panel==="after"){
    add(el,"p","换一批货再回来，看看你上次的决定把货送到了哪。","muted");
    const rows=due(saved);
    if(!rows.length)add(el,"p","货柜后面还没传来消息。");
    for(const {w,r} of rows){
      const row=add(el,"section",null,"stall-card");
      add(row,"h4",w.name+" · "+kinds[r.kind]);add(row,"p",w.followups[r.kind]??"老鲲把「"+w.name+"」留到下一班集市。价签没涨，旁边多了一张写着「没谈成也算数」的纸。");
    }
  }else if(panel==="week"){
    add(el,"p",weekLabel(week)+" 当周 · 北京时间每周一换货。大家同货同起始额度（120 摊票），不动个人余额，不自动发帖。","muted");
    if(saved.week?.id===week){
      const row=add(el,"section",null,"stall-card");
      add(row,"h4","本期已结案");add(row,"p",weeklyWare(week)[saved.week.record.kind]);
      const slip=add(row,"textarea",null,"stall-slip");slip.readOnly=true;slip.rows=3;
      slip.value=receipt(week,saved.week.record);slip.setAttribute("aria-label","不剧透的结案收据");
      btn(row,offline?"选中收据":"复制结案收据",async ()=>{
        if(!offline)try{await navigator.clipboard.writeText(slip.value);notice.textContent="收据已复制，可自行发到讨论区。";return;}catch{}
        slip.focus();slip.select();notice.textContent="已选中收据，可以手动复制。";
      });
    }else drawDeal(weeklyWare(week),true);
  }else{
    if(saved.round>=Math.ceil(WARES.length/3))add(el,"p","本季货都摆过了。还能翻看回头客，或试试每周的同货不同解。","stall-card");
    else{
      const goods=lineup(saved.round);
      for(const w of goods)drawDeal(w,false);
      const canRotate=goods.every(w=>Boolean(saved.deals[w.id]));
      btn(el,"换下一批货",()=>{
        const live=read();
        if(live.round!==saved.round||!lineup(live.round).every(w=>live.deals[w.id]))return;
        const next=rotate(live);if(write(next)){Object.assign(current,{active:null,asked:null,note:"货柜换了一批。上批消息已记到回头客。"});repaint("nav-wares");}
      },{disabled:!canRotate,id:"rotate"});
      if(!canRotate)add(el,"p","把这批货逐件收下或谢绝后，老鲲才会换箱。","muted");
    }
  }
  if(previous)Array.from(el.querySelectorAll("[data-stall-focus]")).find(b=>b.dataset.stallFocus===previous)?.focus({preventScroll:true});
}

import { CHAPTERS, ORDERS, CHALLENGES, ITEM_NAMES } from "./content.js";
import { MACHINES, DIRECTIONS, validateLayout, createSimulation, stepSimulation, reportSimulation } from "./engine.js";

const SAVE_KEY = "recycling-night:android:save:v1";
const SCHEMA = 1;
const MaxHistory = 40;
const PALETTE = ["belt","turn","splitter","merge","buffer","repair","test","pair","sorter","battery","packer","cleaner"];
const FIXED = { source:"来料", sink:"交付", wall:"障碍" };
const GLYPHS = { source:"⇥", sink:"⇤", wall:"×", belt:"═",turn:"╚",splitter:"╠",merge:"╬",buffer:"▣",repair:"✚",test:"⌗",pair:"Ⅱ",sorter:"↯",battery:"▰",packer:"▨",cleaner:"✧",inspect:"⌕",erase:"⨯" };
const DIR = {e:"→",s:"↓",w:"←",n:"↑"};
const REASON = {power:"供电不足","wrong-item":"这台设备无法处理来料","need-pair":"等同款物件配成一对","no-path":"出货方向没有接设备","wrong-way":"下一格的入口方向不对","not-accepted":"该交付口不接收这件货",full:"下游暂时满载"};
const STAGE = {broken:"待修",fixed:"已修",checked:"已质检",paired:"已配对",boxed:"已装箱",dirty:"待清洁"};
const svg = "http://www.w3.org/2000/svg";
const RAW = {appliance:"电器",part:"零件",broken:"故障件",dirty:"待清洗件",clean:"干净件",tested:"已检测件",repaired:"已修复件",paired:"成对件",packed:"成品包",junk:"废件",metal:"金属",wire:"导线",glass:"玻璃",board:"电路板",speaker:"音箱",lamp:"灯具",arcade:"街机",relic:"旧器物"};
const deepCopy = (x) => JSON.parse(JSON.stringify(x));
const rows = [...ORDERS, ...CHALLENGES];
const lookup = new Map(rows.map(order => [order.id,order]));
const main = ORDERS.filter(order => !order.optional);
const keyOf = (x,y) => x + ":" + y;

export function parseBlueprint(value, order) {
  if (typeof value !== "string" || value.length > 28000) return {ok:false, message:"方案码过长。"};
  let p;
  try { p = JSON.parse(value); } catch { return {ok:false,message:"这不是可读的方案码。"}; }
  if (!p || p.v !== SCHEMA || p.order !== order.id || !Array.isArray(p.layout) || p.layout.length > 300)
    return {ok:false,message:"版本或委托不匹配。请到这张方案对应的委托再导入。"};
  const boxed = [];
  for (const cell of p.layout) {
    if (!cell || !Number.isInteger(cell.x) || !Number.isInteger(cell.y) || !Object.hasOwn(MACHINES,cell.type) || !DIRECTIONS.includes(cell.dir))
      return {ok:false,message:"方案含有无法识别的设备。"};
    const t = {x:cell.x,y:cell.y,type:cell.type,dir:cell.dir};
    if (cell.type === "sorter" && typeof cell.filter === "string" && cell.filter.length <= 64) t.filter = cell.filter;
    boxed.push(t);
  }
  const check = validateLayout(order.level,boxed);
  return check.ok ? {ok:true,layout:boxed} : {ok:false,message:"当前委托不能使用这条产线。"};
}
export function restoreSave(raw) {
  const blank = {v:SCHEMA,active:main[0]?.id,completed:{},layouts:{}};
  let p;
  try { p = JSON.parse(raw); } catch { return blank; }
  if (!p || p.v !== SCHEMA) return blank;
  for (const order of rows) {
    const id = order.id;
    const entry = p.completed?.[id];
    if (entry && Number.isFinite(entry.tick) && Number.isFinite(entry.used))
      blank.completed[id] = {tick:entry.tick,used:entry.used};
    const layout = p.layouts?.[id];
    if (Array.isArray(layout)) {
      const result = parseBlueprint(JSON.stringify({v:SCHEMA,order:id,layout}), order);
      if (result.ok) blank.layouts[id] = result.layout;
    }
  }
  if (lookup.has(p.active)) blank.active = p.active;
  return blank;
}

function start() {
  const $ = (id) => document.getElementById(id);
  if (!$("board")) return;
  const node = (tag,text,cls) => {
    const n = document.createElement(tag);
    if (text !== undefined && text !== null) n.textContent = text;
    if (cls) n.className = cls;
    return n;
  };
  const say = (msg,warning=false) => {
    $("report-live").textContent = msg;
    $("report-live").dataset.tone = warning ? "warn":"";
    $("compact-report").textContent = msg;
  };
  const typeLabel = (name) => MACHINES[name]?.label ?? FIXED[name] ?? name;
  function itemLabel(raw) {
    const str = String(raw ?? "");
    if (ITEM_NAMES[str]||RAW[str]) return ITEM_NAMES[str]??RAW[str];
    const split = str.indexOf(".");
    if (split > 0 && STAGE[str.slice(0,split)]) {
      const spec=str.slice(split+1), variant=spec.endsWith("-alt");
      const name=(variant?spec.slice(0,-4):spec);
      return (ITEM_NAMES[name]??RAW[name]??name) + " · " + STAGE[str.slice(0,split)] + (variant?"（乙）":"");
    }
    const replacement = [...str.matchAll(/[A-Za-z]+/g)];
    if (replacement.length === 0 || replacement.some(x=>!RAW[x[0]])) return str;
    return str.replace(/[A-Za-z]+/g,s=>RAW[s]).replace(/[+_:-]/g," · ");
  }
  const messageOf = x => typeof x === "string" ? x : x?.message ?? REASON[x?.reason] ?? x?.reason ?? "设备无法放在这里。";
  let raw;
  try { raw = localStorage.getItem(SAVE_KEY); } catch {}
  let save = restoreSave(raw);
  let order = lookup.get(save.active) ?? main[0];
  let layout = deepCopy(save.layouts[order.id] ?? []);
  let tool = "belt", rotation = "e", sorterFilter = "";
  let focused = 0, orderTab = "main", histories = [];
  let sim, report, timer, running = false, preview = false;
  const tools = () => PALETTE.filter(type=>Object.hasOwn(MACHINES,type) && (!order.level.allowed || order.level.allowed.includes(type)));
  const has = id => Object.hasOwn(save.completed,id);
  const chapterNum = ch => typeof ch.id === "number" ? ch.id : Number(String(ch.id).replace(/\D/g,""));
  const chapterOf = val => CHAPTERS.find(ch=>chapterNum(ch)===Number(val)) ?? CHAPTERS[Number(val)-1];
  function permitted(next) {
    if (CHALLENGES.includes(next)) return true;
    if (next.optional) return next.chapter === 1 || main.some((m,i)=>m.chapter===next.chapter && (!i || has(main[i-1].id)));
    const i = main.indexOf(next);
    return i<=0 || has(main[i-1].id);
  }
  if (!permitted(order)) { order = main.find(permitted) ?? main[0]; layout = deepCopy(save.layouts[order.id]??[]); }
  function persist() {
    try { localStorage.setItem(SAVE_KEY, JSON.stringify(save)); $("save-status").textContent = "进度保存在这台设备"; }
    catch { $("save-status").textContent = "无法保存本机进度，请暂时留在游戏内。"; }
  }
  function saveLayout() {
    save.layouts[order.id] = deepCopy(layout);
    persist();
  }
  function setOrder(next,remember=true) {
    if (!next || !permitted(next)) return;
    stop(false);
    order = next; if(remember){save.active=order.id;persist();}
    layout = deepCopy(save.layouts[order.id] ?? []);
    histories = []; focused = 0; tool = tools()[0] ?? "erase"; rotation = "e";
    sorterFilter = ""; preview = false; resetTrial(false);
    renderOrder(); renderBoard(); renderTools(); say("选设备，布好线路，再点试跑。");
  }
  function renderOrder() {
    const chapter = chapterOf(order.chapter);
    const community = CHALLENGES.includes(order);
    $("chapter-tag").replaceChildren(node("span"), document.createTextNode(community ? "工坊同题 · 本机练习" : "第 " + String(order.chapter).padStart(2,"0") + " 夜 · " +(chapter?.title??"工坊")));
    document.querySelector(".yard").dataset.chapter=String(order.chapter);
    $("yard-title").textContent = community ? "同样的设备，不同的解法。" : chapter?.title ?? "灯亮着，就进来吧。";
    $("yard-note").textContent = community ? "练习结果只留在本机，不会发布或参与排行。" : chapter?.brief ?? "拆开旧物，接好产线。修好的不只是机器。";
    $("order-kicker").textContent = (community?"工坊同题":order.optional?"支线委托":"主线委托") + (order.client ? "  /  "+order.client:"");
    $("order-title").textContent = order.title;
    $("order-story").textContent = order.brief;
    $("order-hint").textContent = order.hint || "先看入料与收货口，再决定传送带朝向。";
    $("goal").replaceChildren(...Object.entries(order.level.goals).map(([kind,count])=>{
      const e = node("span",itemLabel(kind),"goal-chip"); e.append(node("strong","×"+count)); return e;
    }));
    $("board-size").textContent = order.level.width+" × "+order.level.height+" 工坊";
  }
  function currentPaletteLabel() {
    return tool==="inspect" ? "查看" : tool==="erase" ? "橡皮" : (MACHINES[tool]?.label ?? tool);
  }
  function icon(kind, dir) {
    if (kind === "belt") return dir==="e" || dir==="w" ? "═" : "║";
    return GLYPHS[kind] ?? "■";
  }
  function glyphElement(kind,dir) {
    if(["erase","inspect"].includes(kind)) return node("span",icon(kind,dir),"machine-glyph");
    const art = document.createElementNS(svg,"svg");
    const use = document.createElementNS(svg,"use");
    art.setAttribute("class","machine-art");
    art.setAttribute("viewBox","0 0 16 16");
    art.setAttribute("focusable","false");
    use.setAttribute("href","./assets/machines.svg#"+kind);
    if((kind==="belt" || kind==="turn") && dir) use.setAttribute("transform","rotate("+DIRECTIONS.indexOf(dir)*90+" 8 8)");
    art.append(use);
    return art;
  }
  function renderBoard() {
    const board=$("board"), width=order.level.width, height=order.level.height;
    const previous=document.activeElement?.classList?.contains("cell");
    const current=document.activeElement?.dataset?.cell;
    board.style.setProperty("--cols",width);
    const tiles=new Map((report?.tiles??[]).map(t=>[keyOf(t.x,t.y),t]));
    const fixed=new Map(order.level.fixtures.map(t=>[keyOf(t.x,t.y),t]));
    const editable=new Map(layout.map(t=>[keyOf(t.x,t.y),t]));
    const moved=new Set((report?.moves??[]).map(m=>keyOf(...m.to)));
    const jams=new Map((report?.jams??[]).filter(j=>j.reason!=="full"||report.stall).map(t=>[keyOf(t.x,t.y),t]));
    const reuse = board.children.length===width*height && board.dataset.dim===width+"x"+height;
    if (!reuse) { board.replaceChildren(); board.dataset.dim=width+"x"+height; }
    for (let y=0;y<height;y++) for(let x=0;x<width;x++) {
      const idx = y*width+x, key=keyOf(x,y);
      const fixture=fixed.get(key), placed=editable.get(key), active=tiles.get(key), jam=jams.get(key);
      const tile=fixture??placed;
      const b = reuse ? board.children[idx] : node("button",undefined,"cell");
      b.type="button"; b.dataset.cell=String(idx); b.dataset.type=tile?.type??"empty";
      b.dataset.fixed=String(!!fixture); b.dataset.jam=String(!!jam); b.dataset.flow=String(moved.has(key));
      b.tabIndex=idx===focused?0:-1;
      b.setAttribute("aria-label",`${y+1} 行 ${x+1} 列 · ${tile?typeLabel(tile.type):"空地"}${tile?.dir?" "+DIR[tile.dir]:""}${jam?" · "+messageOf(jam):""}`);
      if (fixture) b.setAttribute("aria-disabled","true"); else b.removeAttribute("aria-disabled");
      const content = tile?.type==="source" ? "来料："+(tile.items??[]).map(itemLabel).join("、") :
        tile?.type==="sink" ? "接收："+(tile.accept??[]).map(itemLabel).join("、") : tile ? typeLabel(tile.type):"空地";
      b.title=content+(jam?" · "+messageOf(jam):"");
      const g = tile?icon(tile.type,tile.dir):"";
      const token=active?.items?.length>0 && !["source","sink"].includes(tile?.type);
      const dir=tile?.dir&&tile.type!=="wall"?DIR[tile.dir]:"";
      const signature=(tile?.type??"")+"|"+g+"|"+dir+"|"+(token?"1":"0");
      if(b.dataset.signature!==signature){
        const pieces=[];
        if(g) pieces.push(glyphElement(tile.type,tile.dir));
        if(dir) pieces.push(node("span",dir,"facing"));
        if(token) pieces.push(node("span",undefined,"token"));
        pieces.forEach(child=>child.setAttribute("aria-hidden","true"));
        b.replaceChildren(...pieces); b.dataset.signature=signature;
      }
      if (!reuse) board.append(b);
    }
    if (!reuse && previous && current) board.children[focused]?.focus({preventScroll:true});
  }
  function filterOptions() {
    const select=node("select"); select.id="sorter-filter"; select.setAttribute("aria-label","筛选器直行物料");
    const set=new Set();
    order.level.fixtures.flatMap(f=>[...(f.items??[]),...(f.accept??[])]).forEach(x=>set.add(x));
    Object.keys(order.level.goals).forEach(x=>set.add(x));
    for (const kind of set) { const option=node("option",itemLabel(kind)); option.value=kind; select.append(option); }
    if (set.size && !set.has(sorterFilter)) sorterFilter=set.values().next().value;
    if (set.size) select.value=sorterFilter;
    select.addEventListener("change",()=>{sorterFilter=select.value;});
    return select;
  }
  function renderTools() {
    const p=$("palette");
    p.replaceChildren(...[...tools(),"inspect","erase"].map(type=>{
      const b=node("button"); b.type="button"; b.dataset.tool=type;
      b.setAttribute("aria-pressed",String(type===tool));
      const meta=MACHINES[type];
      const hint=meta?.description ?? (type==="inspect"?"查看格子的设备、货物与堵点，不改布置。":"擦掉已放置设备。");
      const g=glyphElement(type);
      g.setAttribute("aria-hidden","true"); b.append(g,node("span",type==="inspect"?"查看":type==="erase"?"橡皮":meta.label));
      b.title=hint+(meta?" · "+meta.cost+" 点":"");
      return b;
    }));
    $("direction-label").textContent=DIR[rotation];
    $("rotate").disabled=["inspect","erase"].includes(tool);
    const hint=MACHINES[tool]?.description ?? (tool==="inspect"?"点工坊格子查看堵点或物料。":"选中橡皮后点格子，删除已摆设备。");
    $("tool-help").replaceChildren(document.createTextNode(hint));
    if (tool==="sorter") { $("tool-help").append(document.createTextNode(" · 直行 "),filterOptions()); }
    $("board-selection").textContent=currentPaletteLabel()+(["inspect","erase"].includes(tool)?"":" "+DIR[rotation]);
  }
  function renderReport() {
    const count=Object.entries(order.level.goals).reduce((n,[key,val])=> n+Math.min(report?.delivered?.[key]??0,val),0);
    const target=Object.values(order.level.goals).reduce((n,x)=>n+x,0);
    const val=[["轮次",report?.tick??0],["已交付",count+" / "+target]];
    const metricNodes=$("metrics").children;
    val.forEach(([label,value],i)=>{
      if (!metricNodes[i]) { const d=node("div"); d.append(node("small",label),node("strong",value)); $("metrics").append(d); }
      else metricNodes[i].lastElementChild.textContent=value;
    });
    const used=report?.used??validateLayout(order.level,layout).used;
    const total=Number.isFinite(order.level.budget) ? " / "+order.level.budget : "";
    const power=Number.isFinite(order.level.power) ? "　用电 "+(report?.powerUsed??0)+" / "+order.level.power : "";
    $("board-power").textContent="设备 "+(used??0)+total+power;
    $("trial").textContent=running?"■ 暂停试跑":"▶ 试跑产线";
    $("step").disabled=running || !!report?.success || (report?.tick??0)>=maxTicks();
    $("undo").disabled=!histories.length;
    $("exit-preview").hidden=!preview;
    $("step-compact").disabled=$("step").disabled;
    $("trial-compact").textContent=$("trial").textContent;
    $("claim-compact").hidden=preview || !report?.success;
    $("claim").hidden=preview || !report?.success;
    $("claim").textContent=has(order.id)?"查看交付回执":"完成委托";
    $("claim-compact").textContent=$("claim").textContent;
    renderBoard();
  }
  const maxTicks = () => Math.min(360, Math.max(1, order.level.ticks??120));
  function resetTrial(clearNote=true) {
    stop(false); sim=createSimulation(order.level,layout); report=reportSimulation(sim);
    if(clearNote) say(preview?"正在试用他人方案，不会改动你的存档。":"试跑记录已清空，设备保留。");
    renderReport();
  }
  function stop(render=true) {
    if (timer) clearTimeout(timer);
    timer=null; running=false;
    if(render) renderReport();
  }
  function perform() {
    report=stepSimulation(sim);
    renderReport();
    if (report.success) {
      stop();
      say(preview?"试跑达标。此方案未写入存档，也未完成正式委托。":"试跑达标，可以交付。");
      return false;
    }
    if (report.errors?.length) { stop(); say(messageOf(report.errors[0]),true); return false;}
    if (report.tick>=maxTicks()||report.done) {
      stop();
      say(report.jams?.length?"时间到，有 "+report.jams.length+" 处堵点。用「查看」点格子找原因，改完再试。":"时间到，交付还没达标。检查设备输出、原料或收货口。",true);
      return false;
    }
    const jams=report.jams?.filter(j=>j.reason!=="full"||report.stall)??[];
    if (jams.length) say("当前有 "+jams.length+" 处堵点，可单步查看。",true);
    else say("运行中 · "+Number(report.totalMoved??0)+" 次搬运");
    return true;
  }
  function trial() {
    if(running){stop();say("已暂停，可以单步观察。");return;}
    if(!layout.length){say("还没有设备。挑选传送带，把来料接到交付口。",true);return;}
    if(!sim||report?.success||report?.done||report?.tick>=maxTicks())resetTrial(false);
    running=true;
    function tick() { if(running && perform()) timer=setTimeout(tick,105); }
    tick();
  }
  function changeCell(idx) {
    const x=idx%order.level.width, y=Math.floor(idx/order.level.width);
    focused=idx;
    if(running) stop();
    if(order.level.fixtures.some(f=>f.x===x&&f.y===y)) {
      const f=order.level.fixtures.find(f=>f.x===x&&f.y===y);
      const text=f.type==="source"?"来料："+(f.items??[]).map(itemLabel).join("、"):f.type==="sink"?"交付口接收："+(f.accept??[]).map(itemLabel).join("、"):"这是工坊固定障碍。";
      say(text||"这是工坊固定设备。");renderBoard();return;
    }
    if(tool==="inspect"){
      const active=report?.tiles?.find(t=>t.x===x&&t.y===y);
      const jam=report?.jams?.find(t=>t.x===x&&t.y===y);
      if(!active){say("这一格没有设备。");return;}
      const parts=[typeLabel(active.type)+" "+(DIR[active.dir]??"")];
      if(jam)parts.push(messageOf(jam));
      if(active.items?.length)parts.push("货物："+active.items.map(itemLabel).join("、"));
      if(Number.isInteger(active.charge))parts.push("储能 "+active.charge);
      if(Number.isInteger(active.received))parts.push("已接收 "+active.received);
      say(parts.join(" · "),!!jam);renderBoard();return;
    }
    const next=layout.filter(t=>t.x!==x||t.y!==y);
    if(tool!=="erase") next.push({x,y,type:tool,dir:rotation,...(tool==="sorter"&&sorterFilter?{filter:sorterFilter}:{})});
    if(JSON.stringify(next)===JSON.stringify(layout))return;
    const check=validateLayout(order.level,next);
    if(!check.ok){say(messageOf(check.errors?.[0]),true);return;}
    histories.push(layout);
    if(histories.length>MaxHistory)histories.shift();
    layout=next;if(!preview)saveLayout();resetTrial(false);
    say(tool==="erase"?"已移除这个格子的设备。":"已摆放"+typeLabel(tool)+" "+DIR[rotation]+"。");
  }
  function rotate() {
    rotation = DIRECTIONS[(DIRECTIONS.indexOf(rotation)+1)%DIRECTIONS.length];
    renderTools();
    $("rotate").focus({preventScroll:true});
  }
  function undo() {
    if(!histories.length)return;
    layout=histories.pop();
    if(!preview)saveLayout();resetTrial(false);say("已撤销上一次调整。");
  }
  function renderLog() {
    $("log-tabs").querySelectorAll("button").forEach(b=>b.setAttribute("aria-pressed",String(b.dataset.kind===orderTab)));
    $("log-progress").textContent="主线 "+main.filter(o=>has(o.id)).length+" / "+main.length+" 已交付";
    const list=$("log-list"); list.replaceChildren();
    const source=orderTab==="community"?CHALLENGES:ORDERS.filter(o=>!!o.optional===(orderTab==="side"));
    let chapter="";
    let target=list;
    for(const o of source) {
      if(chapter!==o.chapter){chapter=o.chapter;target=node("section",undefined,"log-section"); target.append(node("h3",orderTab==="community"?"工坊任务 · 本机练习":chapterOf(chapter)?.title??"第 "+chapter+" 夜"));list.append(target);}
      const accessible=permitted(o);
      const b=node("button",undefined,"log-row"); b.type="button"; b.dataset.id=o.id;
      b.disabled=!accessible; b.setAttribute("aria-current",String(o.id===order.id));
      b.append(node("span",o.title),node("small",has(o.id)?("已交付 · "+save.completed[o.id].tick+" 步 / "+save.completed[o.id].used+" 点"):accessible?(o.id===order.id?"当前":"打开"):"未解锁"));
      target.append(b);
    }
  }
  const projects=$("local-challenges");
  function renderProjects() {
    projects.hidden=orderTab!=="community";
    projects.replaceChildren();
    if(projects.hidden)return;
    const dayMs=86400000, weekMs=7*dayMs;
    const rotated=Math.floor((Date.now()+8*3600000-Date.UTC(2026,11,14))/weekMs);
    const defaultIndex=((rotated%CHALLENGES.length)+CHALLENGES.length)%CHALLENGES.length;
    const weeklyRow=node("div",undefined,"project-row");
    const weeklyName=node("div","本周同题 · "+CHALLENGES[defaultIndex].title);
    const startWeekly=node("button","开工");
    startWeekly.type="button";
    const selectedWeek=CHALLENGES[defaultIndex];
    startWeekly.onclick=()=>{ $("log-dialog").close(); setOrder(selectedWeek); };
    weeklyRow.append(weeklyName,startWeekly);
    projects.append(weeklyRow);
    projects.append(node("p","本机练习不参与线上排行。群共建与菜园金币外观请在社区网页版使用。","muted"));
  }
  function showLog() { renderLog(); if(!$("log-dialog").open)$("log-dialog").showModal();void renderProjects(); }
  function claim() {
    if(preview||!report?.success)return;
    const previous=save.completed[order.id];
    if(!previous || report.tick<previous.tick || (report.tick===previous.tick && report.used<previous.used))save.completed[order.id]={tick:report.tick,used:report.used??0};
    persist();
    $("outcome-title").textContent=order.title+" · 已交付";
    const next=main.includes(order)?main[main.indexOf(order)+1]:main.find(o=>permitted(o)&&!has(o.id));
    $("outcome-text").textContent=order.ending||"收货口的灯亮了。今晚又有一件旧物重新派上用场。";
    $("continue").hidden=!next||!permitted(next);
    $("continue").onclick=()=>{$("outcome").close();setOrder(next);};
    $("outcome").showModal();
  }
  function openShare() {
    $("blueprint-code").value=JSON.stringify({v:SCHEMA,order:order.id,layout});
    $("share-status").textContent="";
    $("share-dialog").showModal();
  }
  $("board").addEventListener("click",e=>{
    const b=e.target.closest("button[data-cell]"); if(b)changeCell(Number(b.dataset.cell));
  });
  $("board").addEventListener("focusin",e=>{
    if(e.target.matches("button[data-cell]")){
      focused=Number(e.target.dataset.cell);
      const old=$("board").querySelector('button[tabindex="0"]');
      if(old&&old!==e.target)old.tabIndex=-1;
      e.target.tabIndex=0;
    }
  });
  $("board").addEventListener("keydown",e=>{
    const w=order.level.width, h=order.level.height, x=focused%w, y=Math.floor(focused/w);
    const pos={ArrowUp:[x,y-1],ArrowDown:[x,y+1],ArrowLeft:[x-1,y],ArrowRight:[x+1,y]}[e.key];
    if(!pos || !e.target.matches("button[data-cell]"))return;
    e.preventDefault();const [px,py]=pos;
    if(px>=0&&py>=0&&px<w&&py<h)$("board").children[py*w+px]?.focus();
  });
  $("palette").addEventListener("click",e=>{
    const b=e.target.closest("button[data-tool]"); if(!b)return;
    tool=b.dataset.tool;renderTools();
    [...$("palette").children].find(el=>el.dataset.tool===tool)?.focus({preventScroll:true});
  });
  $("open-log").onclick=showLog;
  $("close-log").onclick=()=>$("log-dialog").close();
  $("close-outcome").onclick=()=>$("outcome").close();
  $("outcome-log").onclick=()=>{$("outcome").close();showLog();};
  $("log-tabs").onclick=e=>{
    const b=e.target.closest("button[data-kind]");if(b){orderTab=b.dataset.kind;renderLog();void renderProjects();}
  };
  $("log-list").onclick=e=>{
    const b=e.target.closest("button[data-id]");const selected=b&&lookup.get(b.dataset.id);
    if(selected&&permitted(selected)){$("log-dialog").close();setOrder(selected);}
  };
  $("rotate").onclick=rotate;
  $("undo").onclick=undo;
  $("reset").onclick=()=>resetTrial();
  $("exit-preview").onclick=()=>setOrder(order);
  $("step").onclick=()=>{if(!sim)resetTrial(false);perform();};
  $("trial").onclick=$("trial-compact").onclick=trial;
  $("step-compact").onclick=$("step").onclick;
  $("claim").onclick=$("claim-compact").onclick=claim;
  $("share").onclick=openShare;
  $("close-share").onclick=()=>$("share-dialog").close();
  $("copy-share").onclick=async()=>{
    const target=$("blueprint-code");
    try { await navigator.clipboard.writeText(target.value); $("share-status").textContent="已复制，可发给群友。"; }
    catch { target.select(); $("share-status").textContent="未能自动复制，已选中方案码，可长按手动复制。"; }
  };
  function previewLayout(tiles) {
    stop(false); preview=true; histories=[]; layout=tiles; resetTrial(false);
    say("方案已进入临时试跑，重新打开当前委托可返回自己的布置。");
  }
  $("import-share").onclick=()=>{
    const res=parseBlueprint($("blueprint-code").value,order);
    if(!res.ok){$("share-status").textContent=res.message;return;}
    $("share-dialog").close();
    previewLayout(res.layout);
  };
  document.addEventListener("keydown",e=>{
    if(e.altKey||e.ctrlKey||e.metaKey||e.target?.matches("input,textarea,select,[contenteditable]")||document.querySelector("dialog[open]"))return;
    if(e.key.toLowerCase()==="r"&&!$("rotate").disabled){e.preventDefault();rotate();}
  });
  document.addEventListener("visibilitychange",()=>{if(document.hidden&&running){stop();say("离开工坊，已为你暂停试跑。");}});
  setOrder(order,false);
  // Native back can first close the topmost active dialog. No privileged bridge is exposed.
  Object.defineProperty(window,"closeRecyclingDialog",{value:()=>{
    const open=[...document.querySelectorAll("dialog[open]")].at(-1);
    if(!open)return false;
    open.close(); return true;
  }});

}

if (typeof document !== "undefined") start();

// Independent Night Season transactions. Local nontransferable counters only.
// No timers, predictions from AI, server reads, main-campaign actions or farm wallet.
export const NIGHT_VERSION=1;
export const NIGHT_INSPECTIONS=2;
export const NIGHT_BARGAINS=2;
export const NIGHT_STOCK=3;
export const NIGHT_PART_CAP=12;
const MAX_HISTORY=1400;
const MODES=['story','roam','weekly'];
const DAY=86_400_000,WEEK=7*DAY,SHANGHAI=8*60*60*1000;
const WEEK_ZERO=Date.UTC(2025,0,6);
const OUTCOMES=['return','sell','hold','pass','donate'];
const names={return:'按凭证归还',sell:'售出',hold:'暂存',pass:'未收货',donate:'回收拆件'};
const owns=(o,k)=>Object.prototype.hasOwnProperty.call(o,k);
const list=(x)=>Array.isArray(x)?x:[];
const rec=(x)=>x!==null&&typeof x==='object'&&!Array.isArray(x);
const int=(n,a,b)=>Number.isSafeInteger(n)&&n>=a&&n<=b;
const id=(x)=>typeof x==='string'&&/^[a-z0-9][a-z0-9_-]{0,79}$/i.test(x)&&!['constructor','prototype'].includes(x);
const str=(x,size=4000)=>typeof x==='string'&&x.length>0&&x.length<=size;
const cmp=(a,b)=>a<b?-1:a>b?1:0;
const stableSeed=(s)=>typeof s==='number'&&Number.isSafeInteger(s)?String(s):typeof s==='string'?s.slice(0,100):'quiet-counter';
const hash=(s)=>{let h=2166136261;for(let i=0;i<s.length;i++){h^=s.charCodeAt(i);h=Math.imul(h,16777619);}return h>>>0;};
const eligible=(s,scene)=>!scene.requires||s.outcomes[scene.requires.sceneId]===scene.requires.outcome;
const evidenceAllowed=(selected,requires)=>list(requires).every(k=>selected.includes(k));
const proofIds=(v)=>Array.isArray(v)&&v.length<=8&&v.every(id)&&new Set(v).size===v.length;
const proofAccess=(item,option)=>(!option.afterRepair||item.repaired)&&(!option.beforeRepair||!item.repaired)&&
  evidenceAllowed(item.evidence,option.requires);
function proofReason(item,option){
  if(option.afterRepair&&!item.repaired)return '需先修整';
  if(option.beforeRepair&&item.repaired)return '须保留原貌，修整后不可选';
  return '需先鉴定对应凭证';
}
const proofFingerprint=x=>x?[x.sceneId,list(x.evidence),x.clueId??null]:null;
const money=(x)=>Math.max(0,Math.min(x,100_000));

export function nightWeekKey(when=Date.now()){
  const t=typeof when==='number'?when:when instanceof Date?when.getTime():Date.parse(when);
  if(!Number.isFinite(t))return null;
  const d=new Date(t+SHANGHAI);
  if(!Number.isFinite(d.getTime()))return null;
  d.setUTCHours(0,0,0,0);
  d.setUTCDate(d.getUTCDate()-((d.getUTCDay()+6)%7));
  return d.toISOString().slice(0,10);
}
const safeWeek=(key)=>typeof key==='string'&&/^\d{4}-\d{2}-\d{2}$/.test(key)&&nightWeekKey(key)===key;
function weeklyPick(catalog,key,latestKey){
  const options=list(catalog.weeks);
  if(!safeWeek(key)||!options.length)return null;
  const weekNo=Math.round((Date.parse(key+'T00:00:00Z')-WEEK_ZERO)/WEEK);
  const index=((weekNo%options.length)+options.length)%options.length;
  const w=options[index];
  if(!rec(w)||!id(w.id))return null;
  return {id:w.id,key,title:w.title,brief:w.brief,startingCash:w.startingCash??300,parts:w.parts??2,
    archived:safeWeek(latestKey)&&key<latestKey,index};
}
export function listNightWeeks(catalog,when=Date.now(),size=9){
  const latest=nightWeekKey(when);
  if(!latest)return [];
  const n=int(size,1,52)?size:9;
  return Array.from({length:n},(_,i)=> {
    const key=new Date(Date.parse(latest+'T00:00:00Z')-i*WEEK).toISOString().slice(0,10);
    return weeklyPick(catalog,key,latest);
  }).filter(Boolean);
}
export const nightSaveKey=s=>s?.slot?'border-pawn:night:v1:'+s.slot:null;

const artFor=Object.freeze({paper:'logbook',kitchen:'tin',ornament:'token',cloth:'map',signal:'radio',tool:'key'});
function adaptWare(w){
  const restore=list(w.destinations).find(x=>x.id==='restore');
  const workbench=restore?{
    label:w.repair?.label??'用零件做保留痕迹的修整',
    detail:(w.repair?.detail??'')+' 修好可打开修整买家的选项。其他买家会重估旧貌。',
    parts:Math.min(4,Math.max(1,Math.ceil((w.repair?.cost??restore.cost??8)/7))),
    delta:['paper','ornament','cloth'].includes(w.kind)?-4:Math.min(8,w.repair?.delta??3),requires:['repair'],
  }:w.repair;
  return {
    id:w.id,title:w.name,seller:w.seller??'夜班来客',opening:w.pitch,
    item:{name:w.name,art:w.art??artFor[w.kind]??'tin',condition:w.condition,ask:w.asking,value:w.base,
      tier:w.tier,category:w.category,material:w.material},
    clues:list(w.inspections).map(c=>({id:c.id,label:c.label,detail:c.detail,discount:Math.max(-(c.delta??0),0),
      valueDelta:c.delta??0,evidence:[...new Set([c.id,...list(c.evidence)])]})),
    buyers:list(w.destinations).map(x=>({id:x.id,name:x.label,
      offer:x.id==='restore'?Math.max(1,x.offer-(x.cost??0)):x.offer,note:x.note,ending:x.end,
      afterRepair:x.id==='restore',requires:typeof x.requires==='string'?[x.requires]:list(x.requires)})),
    claims:list(w.claims),repair:workbench,donateParts:w.donateParts,passEnding:w.passEnding??w.return,donateEnding:w.donateEnding,
  };
}

function templates(catalog,mode,key,seed,latestKey=key){
  if(!rec(catalog))return {rows:[],weekly:null};
  if(mode==='weekly'){
    const weekly=weeklyPick(catalog,key,latestKey);
    const w=weekly&&catalog.weeks[weekly.index];
    return {rows:list(w?.scenes).map(scene=>({scene,chapter:{id:w.id,title:w.title,brief:w.brief}})),weekly};
  }
  if(mode==='roam'){
    const order=list(catalog.wares).map(data=>({data,weight:hash(seed+'\u0000'+(data?.id??''))}))
      .sort((a,b)=>a.weight-b.weight||cmp(a.data?.id??'',b.data?.id??''));
    return {rows:order.map(({data})=>({scene:rec(data)?adaptWare(data):null,chapter:{id:'roaming',title:'夜班漫游',brief:'本轮旧货单不重复。'}})),weekly:null};
  }
  return {rows:list(catalog.chapters).flatMap(c=>rec(c)?list(c.scenes).map(scene=>({scene,chapter:{id:c.id,title:c.title,brief:c.brief}}))
    :[{scene:null,chapter:{}}]),weekly:null};
}
function validateRows(rows){
  if(!rows.length||rows.length>160)return ['没有可用的夜班目录'];
  const seen=new Set(), errors=[], incoming=new Map();
  for(const {scene} of rows){
    const links=[scene?.revealFor,...list(scene?.clues).map(x=>x?.revealFor)];
    for(const link of links){
      if(rec(link)&&id(link.sceneId)&&proofIds(link.evidence)){
        const values=incoming.get(link.sceneId)??[];
        incoming.set(link.sceneId,[...new Set([...values,...link.evidence])]);
      }
    }
  }
  for(const {scene:s,chapter:c} of rows){
    if(!rec(s)||!id(s.id)||seen.has(s.id)){errors.push('案件标识无效或重复');continue;}
    if(!id(c.id)||!str(s.title,180)||!str(s.seller,140)||!str(s.opening)||!rec(s.item)||!str(s.item.name,180)||
       !int(s.item.ask,1,15000)||!int(s.item.value,1,15000))errors.push(s.id+': 基本账目信息不完整');
    if(s.requires&&(!rec(s.requires)||!seen.has(s.requires.sceneId)||!OUTCOMES.includes(s.requires.outcome)))
      errors.push(s.id+': 分支应引用先前案件和有效去向');
    const clues=list(s.clues), offered=new Set(), linked=incoming.get(s.id)??[];
    const links=[s.revealFor,...clues.map(x=>x?.revealFor)].filter(x=>x!==undefined);
    for(const link of links){
      if(!rec(link)||!seen.has(link.sceneId)||!proofIds(link.evidence)||!link.evidence.length||
        (link.clueId!==undefined&&!clues.some(x=>x?.id===link.clueId)))
        errors.push(s.id+': 补证联络必须指向先前在柜旧物');
    }
    seen.add(s.id);
    if(clues.length>10||new Set(clues.map(x=>x?.id)).size!==clues.length||
       clues.some(x=>!rec(x)||!id(x.id)||!str(x.label,120)||!str(x.detail)||
         (x.discount!==undefined&&!int(x.discount,0,3000))||(x.valueDelta!==undefined&&!int(x.valueDelta,-3000,3000))||
         (x.evidence!==undefined&&!proofIds(x.evidence))))
      errors.push(s.id+': 鉴定证据无效');
    for(const token of [...linked,...list(s.repair?.evidence)])offered.add(token);
    for(const q of clues)for(const token of list(q?.evidence))offered.add(token);
    // Future visits and repair can add proof without consuming these two local inspection spots.
    const covers=(k,extras=[])=>{const sets=[[],...clues.map(q=>list(q?.evidence))];for(const a of sets)for(const b of sets)
      if(k.every(token=>extras.includes(token)||a.includes(token)||b.includes(token)))return true;return false;};
    for(const [k,kind] of [['buyers','买家'],['claims','来认领的人']]){
      const xs=list(s[k]);
      if(xs.length>8||new Set(xs.map(x=>x?.id)).size!==xs.length||
        xs.some(x=>!rec(x)||!id(x.id)||!str(x.name,180)||
          (k==='buyers'&&!int(x.offer,1,20000))||(k==='claims'&&x.fee!==undefined&&!int(x.fee,0,800))||
          (x.beforeRepair!==undefined&&typeof x.beforeRepair!=='boolean')||(x.afterRepair!==undefined&&typeof x.afterRepair!=='boolean')||
          (x.beforeRepair&&x.afterRepair)||(x.afterRepair&&!s.repair)||
          (x.requires!==undefined&&(!Array.isArray(x.requires)||x.requires.length>16||x.requires.some(token=>!offered.has(token))||
            !covers(x.requires,[...linked,...(x.beforeRepair?[]:list(s.repair?.evidence))])))))
        errors.push(s.id+': '+kind+'或证据条件无效');
    }
    if(s.repair!==undefined&&(!rec(s.repair)||!str(s.repair.label,120)||!str(s.repair.detail)||
      !int(s.repair.parts,1,8)||!int(s.repair.delta,-8000,8000)||
      (s.repair.requires!==undefined&&(!Array.isArray(s.repair.requires)||!covers(s.repair.requires)))||
      (s.repair.evidence!==undefined&&!proofIds(s.repair.evidence))))
      errors.push(s.id+': 修理规则无效');
    if(s.donateParts!==undefined&&!int(s.donateParts,1,8))errors.push(s.id+': 零件数量无效');
  }
  return errors;
}
export function validateNightCatalog(catalog) {
  if(!rec(catalog)||!['chapters','wares','weeks'].some(k=>list(catalog[k]).length))return ['没有可用的夜班目录'];
  const errors=[];
  for(const mode of ['story','roam']){
    if(list(mode==='story'?catalog?.chapters:catalog?.wares).length)
      errors.push(...validateRows(templates(catalog,mode,null,'quiet-counter').rows));
  }
  const weeks=list(catalog?.weeks);
  if(new Set(weeks.map(w=>w?.id)).size!==weeks.length)errors.push('每周挑战标识重复');
  for(const w of weeks){
    if(!rec(w)||!id(w.id)||!str(w.title,180)||!int(w.startingCash??300,1,15000)||!int(w.parts??2,0,NIGHT_PART_CAP)){
      errors.push('每周预算或说明无效');continue;
    }
    errors.push(...validateRows(list(w.scenes).map(scene=>({scene,chapter:w}))));
  }
  return errors;
}
function fingerprint(rows,weekly){
  const shape=rows.map(({scene:s,chapter:c})=>[
    s.id,c.id,s.item.ask,s.item.value,s.requires?[s.requires.sceneId,s.requires.outcome]:null,
    list(s.clues).map(x=>[x.id,x.discount??0,x.valueDelta??0,list(x.evidence),proofFingerprint(x.revealFor)]),
    list(s.buyers).map(x=>[x.id,x.offer,list(x.requires),x.afterRepair===true,x.beforeRepair===true]),
    list(s.claims).map(x=>[x.id,x.fee??0,list(x.requires),x.afterRepair===true,x.beforeRepair===true]),
    s.repair?[s.repair.parts,s.repair.delta,list(s.repair.requires),list(s.repair.evidence)]:null,s.donateParts??2,
    proofFingerprint(s.revealFor),
  ]);
  return hash(JSON.stringify([weekly?.id,weekly?.startingCash,weekly?.parts,shape])).toString(16).padStart(8,'0');
}
function slotFor(mode,key){return mode==='weekly'?'weekly:'+key:mode;}
function viewRows(state,catalog){
  return templates(catalog,state.mode,state.weekKey,state.seed,state.latestWeekKey);
}
function activate(state,rows,from){
  const next=rows.findIndex((r,i)=>i>=from&&eligible(state,r.scene));
  const c=rows[next]?.scene;
  return {...state,index:next,sceneId:c?.id??null,phase:c?'intake':'end',inspected:[],evidence:[],
    bargaining:0,accepted:false,price:c?.item.ask??0,lastOffer:null,repaired:false,result:null};
}
export function createNightGame(catalog,options={}){
  const mode=MODES.includes(options.mode)?options.mode:'story';
  const seed=mode==='roam'?stableSeed(options.seed):mode;
  const latestWeekKey=mode==='weekly'?nightWeekKey(options.isoDate??Date.now()):null;
  const weekKey=mode==='weekly'?(options.weekKey??latestWeekKey):null;
  const {rows,weekly}=templates(catalog,mode,weekKey,seed,latestWeekKey);
  const errors=validateRows(rows);
  if(mode==='weekly'&&(!weekly||(latestWeekKey&&weekKey>latestWeekKey)||!int(weekly.startingCash,1,15000)||!int(weekly.parts,0,NIGHT_PART_CAP)))errors.push('挑战周次或预算无效');
  const initial={version:NIGHT_VERSION,mode,slot:slotFor(mode,weekKey),seed,weekKey,latestWeekKey,
    weekly,signature:errors.length?'':fingerprint(rows,weekly),cash:weekly?.startingCash??480,parts:weekly?.parts??3,
    inventory:[],outcomes:{},archive:[],actions:[],salvaged:[],relief:[],errors};
  return activate(initial,errors.length?[]:rows,0);
}
export function currentNightScene(state,catalog){
  if(!state?.sceneId)return null;
  return viewRows(state,catalog).rows[state.index]?.scene??null;
}
const fail=(s,message)=>({ok:false,state:s,message});
function allowance(s,c){
  const discount=list(c.clues).filter(x=>s.inspected.includes(x.id)).reduce((p,x)=>p+(x.discount??0),0);
  return Math.max(Math.ceil(c.item.ask*.5),c.item.ask-discount);
}
function sceneRow(s,rows){return rows[s.index];}
function inventoryItem(s,id){return s.inventory.find(x=>x.sceneId===id);}
function make(s,patch,message,act){
  if(s.actions.length>=MAX_HISTORY)return fail(s,'账本操作已达上限');
  return {ok:true,state:{...s,...patch,actions:[...s.actions,act]},message};
}
const canBuy=(s,c)=>s.phase==='intake'&&s.cash>=s.price&&s.inventory.length<NIGHT_STOCK;
function received(s,c,buyer,item){
  return Math.max(0,buyer.offer+(item.repaired&&!buyer.afterRepair?c.repair?.delta??0:0));
}
function cluesBetween(s,c){
  const bound=allowance(s,c), gap=Math.max(2,Math.ceil(c.item.ask*.08));
  const d=list(c.clues).filter(x=>s.inspected.includes(x.id)).reduce((p,x)=>p+(x.valueDelta??0),s.repaired?c.repair?.delta??0:0);
  return {low:Math.max(1,bound-gap),high:Math.min(c.item.ask,bound+gap),value:money(c.item.value+d)};
}
function pendingScene(s,rows,requested){
  const current=sceneRow(s,rows)?.scene;
  const sceneId=requested??current?.id;
  const item=inventoryItem(s,sceneId);
  if(!item)return null;
  if(s.phase==='held'&&!item.stored&&current?.id===sceneId)return {scene:current,item,active:true};
  if(item.stored&&['intake','end'].includes(s.phase)){
    const scene=rows.find(r=>r.scene.id===sceneId)?.scene;
    return scene?{scene,item,active:false}:null;
  }
  return null;
}
function recordOutcome(s,c,item,type,proceeds,parts,story,active,act,custom={}){
  const paid=item?.paid??0;
  const result={sceneId:c.id,type,title:c.title,item:c.item.name,paid,revenue:proceeds,cashDelta:proceeds-paid,parts,story,...custom};
  return make(s,{
    phase:active?'result':s.phase, result,cash:s.cash+proceeds,parts:Math.min(NIGHT_PART_CAP,s.parts+parts),
    inventory:item&&type!=='hold'?s.inventory.filter(x=>x!==item):type==='hold'?s.inventory.map(x=>x===item?{...x,stored:true}:x):s.inventory,
    archive:[...s.archive,result],outcomes:{...s.outcomes,[c.id]:type},
  },story,act);
}
const noFields=(a)=>Object.keys(a).length===1;
function cleanAction(a){
  if(!rec(a)||typeof a.type!=='string')return null;
  if(['buy','repair','hold','pass','next','salvage','relief'].includes(a.type))return noFields(a)?{type:a.type}:null;
  if(a.type==='inspect')return id(a.id)&&Object.keys(a).length===2?{type:a.type,id:a.id}:null;
  if(a.type==='offer')return int(a.amount,1,15000)&&Object.keys(a).length===2?{type:a.type,amount:a.amount}:null;
  if(['sell','return','donate'].includes(a.type)){
    const allowed=a.type==='donate'?['type','sceneId']:['type','id','sceneId'];
    if(Object.keys(a).some(k=>!allowed.includes(k))||(a.sceneId!==undefined&&!id(a.sceneId))||(a.type!=='donate'&&!id(a.id)))return null;
    return {type:a.type,...(a.id===undefined?{}:{id:a.id}),...(a.sceneId===undefined?{}:{sceneId:a.sceneId})};
  }
  return null;
}
export function performNightAction(state,catalog,raw){
  const act=cleanAction(raw);
  if(!act||!state||state.errors?.length)return fail(state,'此操作无效');
  const {rows}=viewRows(state,catalog), cur=sceneRow(state,rows), c=cur?.scene;
  if(!c&&state.phase!=='end')return fail(state,'案件现在无法读取');
  switch(act.type){
    case 'inspect':{
      if(state.phase!=='intake'||state.inspected.length>=NIGHT_INSPECTIONS||state.inspected.includes(act.id))
        return fail(state,'鉴定位置已用完或线索已看');
      const clue=list(c.clues).find(x=>x.id===act.id);
      if(!clue)return fail(state,'没有这条线索');
      const links=[c.revealFor,clue.revealFor].filter(x=>x&&(!x.clueId||x.clueId===clue.id));
      let linked=false;
      const inventory=state.inventory.map(item=>{
        if(!item.stored)return item;
        const data=links.filter(link=>link.sceneId===item.sceneId).flatMap(link=>link.evidence);
        if(!data.length||data.every(e=>item.evidence.includes(e)))return item;
        linked=true;
        return {...item,evidence:[...new Set([...item.evidence,...data])]};
      });
      return make(state,{inspected:[...state.inspected,clue.id],evidence:[...new Set([...state.evidence,...list(clue.evidence)])],
        inventory},clue.detail+(linked?' 已补进先前暂存旧物的凭证。':''),act);
    }
    case 'offer':{
      if(state.phase!=='intake'||state.accepted||state.bargaining>=NIGHT_BARGAINS||act.amount>=c.item.ask||act.amount>state.cash)
        return fail(state,'报价须低于要价、付得起，且每件最多两次');
      const accepted=act.amount>=allowance(state,c);
      return make(state,{bargaining:state.bargaining+1,accepted,price:accepted?act.amount:c.item.ask,
        lastOffer:{amount:act.amount,accepted}},accepted?'认可这口价。':'客人没有接受，还可以按当前要价处理。',act);
    }
    case 'buy':{
      if(!c||!canBuy(state,c))return fail(state,'周转银或货位不够；也可以谢绝，不会卡关');
      const row={sceneId:c.id,name:c.item.name,paid:state.price,stored:false,repaired:false,evidence:[...state.evidence]};
      return make(state,{phase:'held',cash:state.cash-state.price,inventory:[...state.inventory,row]},c.buyEnding??'已收下并记入账本。',act);
    }
    case 'repair':{
      const held=c&&inventoryItem(state,c.id), r=c?.repair;
      if(state.phase!=='held'||!held||held.repaired||!r||state.parts<r.parts||!evidenceAllowed(held.evidence,r.requires))return fail(state,'无可修整的在柜物件或零件不足');
      const evidence=[...new Set([...held.evidence,...list(r.evidence)])];
      const inventory=state.inventory.map(x=>x===held?{...x,repaired:true,evidence}:x);
      return make(state,{inventory,parts:state.parts-r.parts,repaired:true,evidence},r.detail,act);
    }
    case 'hold':{
      const held=c&&inventoryItem(state,c.id);
      if(state.phase!=='held'||!held)return fail(state,'没有可暂存的物件');
      return recordOutcome(state,c,held,'hold',0,0,c.holdEnding??'放入待判区，占一个货位。',true,act,{cashDelta:0});
    }
    case 'pass':{
      if(state.phase!=='intake')return fail(state,'只能在付钱之前婉拒');
      return recordOutcome(state,c,null,'pass',0,0,c.passEnding??'客人收回物件，晚些再谈。',true,act);
    }
    case 'return':case 'sell':case 'donate':{
      const found=pendingScene(state,rows,act.sceneId);
      if(!found)return fail(state,'没有可以处理的物件');
      const {scene,item,active}=found;
      if(act.type==='donate')return recordOutcome(state,scene,item,'donate',0,Math.min(NIGHT_PART_CAP-state.parts,scene.donateParts??2),
        scene.donateEnding??'拆出可用维修零件，没有回收银。',active,act);
      const options=list(act.type==='sell'?scene.buyers:scene.claims);
      const who=options.find(x=>x.id===act.id);
      if(!who)return fail(state,'这个去向不存在');
      if(!proofAccess(item,who))return fail(state,proofReason(item,who));
      const payout=act.type==='sell'?received(state,scene,who,item):item.paid+(who.fee??0);
      return recordOutcome(state,scene,item,act.type,payout,0,who.ending??who.note??'去向已记清。',active,act,
        {partner:who.id,repaired:item.repaired});
    }
    case 'next':{
      if(state.phase!=='result')return fail(state,'先办完柜台上的事');
      const next=activate(state,rows,state.index+1);
      return make(state,next,next.phase==='end'?'暂告打烊。旧案和暂存仍可查看。':'下一位夜班客人来了。',act);
    }
    case 'salvage':{
      if(!cur||!['intake','held'].includes(state.phase)||state.parts>=2||state.salvaged.includes(cur.chapter.id))
        return fail(state,'本段的拆件补给已用过，或仍有备用件');
      return make(state,{parts:Math.min(NIGHT_PART_CAP,state.parts+2),salvaged:[...state.salvaged,cur.chapter.id]},
        '从废件盒拆出两枚内部修理零件。',act);
    }
    case 'relief':{
      if(!cur||state.mode==='weekly'||state.phase!=='intake'||state.cash>=80||state.relief.includes(cur.chapter.id))
        return fail(state,'当前不符合柜台内部周转补给条件');
      return make(state,{cash:state.cash+110,relief:[...state.relief,cur.chapter.id]},'收到一次内部备用金 110 银。',act);
    }
  }
  return fail(state,'此操作无效');
}

const option=(type,label,config={})=>({type,label,disabled:false,...config});
function dispositionOptions(s,c,item,past=false){
  const scene=past?{sceneId:c.id}:{};
  const options=[];
  for(const x of list(c.buyers)){
    const allowed=proofAccess(item,x);
    options.push(option('sell','售给 '+x.name,{id:x.id,...scene,disabled:!allowed,reason:allowed?null:proofReason(item,x),
      proceeds:received(s,c,x,item),detail:x.note??null}));
  }
  for(const x of list(c.claims)){
    const allowed=proofAccess(item,x);
    options.push(option('return','归还给 '+x.name,{id:x.id,...scene,disabled:!allowed,reason:allowed?null:proofReason(item,x),
      proceeds:item.paid+(x.fee??0),detail:x.note??null}));
  }
  if(!past)options.push(option('hold','先放入待判库', {detail:'暂时不结款，占一个货位，可在以后继续处理。'}));
  options.push(option('donate','捐作维修零件',{...scene,parts:Math.min(NIGHT_PART_CAP-s.parts,c.donateParts??2),
    detail:'不回收周转银，只拆出可用零件。'}));
  return options;
}
export function getNightView(state,catalog){
  const {rows,weekly}=viewRows(state,catalog), row=sceneRow(state,rows), c=row?.scene;
  const options=[], s=state;
  const inventory=s.inventory.map(item=>{
    const scene=rows.find(r=>r.scene.id===item.sceneId)?.scene;
    const canDispose=item.stored&&['intake','end'].includes(s.phase);
    return {...item,scene,options:scene&&canDispose?dispositionOptions(s,scene,item,true):[]};
  });
  if(!s.errors?.length){
    if(s.phase==='intake'){
      for(const clue of list(c.clues)){
        const known=s.inspected.includes(clue.id), limited=!known&&s.inspected.length>=NIGHT_INSPECTIONS;
        options.push(option('inspect',clue.label,{id:clue.id,disabled:known||limited,known,
          reason:known?'已鉴定':limited?'本单只可看两处':null,detail:known?clue.detail:null}));
      }
      options.push(option('offer','试着还价',{disabled:s.accepted||s.bargaining>=NIGHT_BARGAINS,
        max:Math.min(s.cash,c.item.ask-1),min:1,
        reason:s.accepted?'报价已接受':s.bargaining>=NIGHT_BARGAINS?'还价次数已用完':null}));
      options.push(option('buy','收下并垫付',{disabled:!canBuy(s,c),cost:s.price,
        reason:s.cash<s.price?'周转银不够':s.inventory.length>=NIGHT_STOCK?'库位已满':null}));
      options.push(option('pass','婉拒这笔'));
      if(s.mode!=='weekly'&&s.cash<80&&!s.relief.includes(row.chapter.id))options.push(option('relief','申请内部周转补给'));
    }
    if(s.phase==='held'){
      const x=inventoryItem(s,c.id);
      if(c.repair)options.push(option('repair',c.repair.label,{disabled:x.repaired||s.parts<c.repair.parts||!evidenceAllowed(x.evidence,c.repair.requires),
        costParts:c.repair.parts,delta:c.repair.delta,detail:c.repair.detail,
        reason:x.repaired?'已经修整':s.parts<c.repair.parts?'零件不足':!evidenceAllowed(x.evidence,c.repair.requires)?'缺少检修信息':null}));
      options.push(...dispositionOptions(s,c,x));
    }
    if(c&&['intake','held'].includes(s.phase)&&s.parts<2&&!s.salvaged.includes(row.chapter.id))
      options.push(option('salvage','检查废件盒',{parts:2,detail:'每一段可拆用一次，不含周转银。'}));
    if(s.phase==='result')options.push(option('next','下一位夜班来客'));
  }
  return {
    scene:c??null,chapter:row?.chapter??null,phase:s.phase,mode:s.mode,options,inventory,
    estimate:c?cluesBetween(s,c):null,price:s.price,evidence:[...s.evidence],inspected:[...s.inspected],
    cash:s.cash,parts:s.parts,supplies:{cash:s.cash,parts:s.parts,stockUsed:inventory.length,stockLimit:NIGHT_STOCK},
    archive:[...s.archive],result:s.result,errors:[...s.errors],lastOffer:s.lastOffer,weekly:weekly??null,
    index:s.index,total:rows.length,stockLimit:NIGHT_STOCK,inspectionsLeft:NIGHT_INSPECTIONS-s.inspected.length,
    bargainsLeft:NIGHT_BARGAINS-s.bargaining,restoreWarning:s.restoreWarning??null,
  };
}

/** Plain text only, deliberately excludes title, story, attribution and unplayed cases. */
export function receiptText(state,sceneId){
  const records=list(state?.archive);
  const row=sceneId===undefined?records.at(-1):records.findLast(record=>record.sceneId===sceneId);
  if(!row)return null;
  const amount=row.cashDelta===0?'本次未记收支':row.cashDelta>0?'净入 '+row.cashDelta+' 银':'净出 '+(-row.cashDelta)+' 银';
  const repair=row.parts>0?' · 回收 '+row.parts+' 枚零件':'';
  return '边境当铺 · 夜班回执\n处理：'+(names[row.type]??'结账')+' · '+amount+repair;
}

/** Replays a bounded action ledger; derived balances and clues in raw JSON are ignored. */
export function restoreNightGame(raw,catalog,options={}){
  const fallback=()=>createNightGame(catalog,options);
  if(raw===undefined||raw===null||raw==='')return fallback();
  if(typeof raw==='string'){
    if(raw.length>1_200_000)return {...fallback(),restoreWarning:'旧夜班账本过大，未加载。'};
    try{raw=JSON.parse(raw);}catch{return {...fallback(),restoreWarning:'旧夜班账本无法读取，未加载。'};}
  }
  if(!rec(raw)||raw.version!==NIGHT_VERSION||!MODES.includes(raw.mode)||(!Array.isArray(raw.actions))||
       raw.actions.length>MAX_HISTORY||(raw.mode==='weekly'&&(!safeWeek(raw.weekKey)||!safeWeek(raw.latestWeekKey))))
    return {...fallback(),restoreWarning:'旧夜班账本与此版本不兼容，未加载。'};
  if(MODES.includes(options.mode)&&raw.mode!==options.mode || options.weekKey&&raw.weekKey!==options.weekKey)
    return {...fallback(),restoreWarning:'这是另一个夜班档口的账本，未加载。'};
  let state=createNightGame(catalog,{mode:raw.mode,seed:raw.seed,weekKey:raw.weekKey,isoDate:raw.latestWeekKey});
  if(state.errors.length||state.signature!==raw.signature||state.slot!==raw.slot)
    return {...state,restoreWarning:'旧夜班目录已变化，未加载以前的银和交易。'};
  for(const action of raw.actions){
    const out=performNightAction(state,catalog,action);
    if(!out.ok)return {...state,restoreWarning:'已恢复到上一条有效账目。'};
    state=out.state;
  }
  return state;
}

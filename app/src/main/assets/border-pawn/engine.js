// Border Pawn: deterministic, offline game rules. Narrative text never controls price or funds.
export const VERSION = 1;
export const MAX_BARGAINS = 2;
export const MAX_INSPECTIONS = 2;
export const STOCK_LIMIT = 3;
export const PROMISE_FLAGS = Object.freeze({kept:'promised-kept',broken:'promised-broken'});
export const MAX_CASES = 128;
const ACTION_LIMIT = 2500;
const START_CASH = 480;
const RELIEF_THRESHOLD = 80;
const RELIEF_AMOUNT = 100;
export const FACTIONS = Object.freeze(['locals','guild','outpost']);
const FACTION_NAMES = Object.freeze({locals:'街坊',guild:'商会',outpost:'边境站'});
const owns = (obj,key) => Object.prototype.hasOwnProperty.call(obj,key);
const record = x => x && typeof x === 'object' && !Array.isArray(x);
const int = (x,lo,hi) => Number.isSafeInteger(x) && x>=lo && x<=hi;
const safeId = (x) => typeof x === 'string' && /^[a-z0-9][a-z0-9_-]{0,63}$/i.test(x) &&
  !['__proto__','constructor','prototype'].includes(x);
const text = (x,max=2000) => typeof x === 'string' && x.length > 0 && x.length <= max;
const bounded = (n,lo,hi) => Math.min(hi,Math.max(lo,n));
const list = (xs) => Array.isArray(xs) ? xs : [];
const show = (n) => n + ' 营运币';
const durationCase = (c) => c.arc ?? 0;
const finishRep = (n) => bounded(n,-10,20);

/** Fail closed on malformed local data. This is not a network content importer. */
export function validateCases(cases) {
  const errors = [];
  if (!Array.isArray(cases) || !cases.length || cases.length > MAX_CASES) return ['案件数量无效'];
  const seen = new Set();
  const positions = new Map(cases.map((c,i)=>[c?.id,i]));
  for (const [index,c] of cases.entries()) {
    if (!record(c) || !safeId(c.id)) { errors.push('案件标识无效'); continue; }
    const error = (s) => errors.push(c.id+': '+s);
    if (seen.has(c.id)) error('案件标识重复');
    const requirement = c.requires;
    if (requirement && (!record(requirement)||!safeId(requirement.flag)||!seen.has(requirement.flag)||!text(requirement.value,96)))
      error('前置条件必须指向前序案件');
    if(record(requirement)&&Object.values(PROMISE_FLAGS).includes(requirement.value)){
      const src=cases[positions.get(requirement.flag)];
      const dueIndex=positions.get(src?.promise?.due);
      if(!Number.isInteger(dueIndex)||dueIndex>=index) error('承诺回访须排在原委托到期之后');
    }
    seen.add(c.id);
    if(c.promise!==undefined){
      const promise=c.promise,due=positions.get(promise?.due);
      if(!record(promise)||!Number.isInteger(due)||due<=index||cases[due]?.requires||
         !text(promise.label,100)||!text(promise.intro)||!text(promise.fulfilled)||!text(promise.broken)||
         (promise.reward!==undefined&&!int(promise.reward,0,500))||
         (promise.trust!==undefined&&!FACTIONS.includes(promise.trust)))
        error('承诺必须有更后面的无条件到期案件和完整的结果文案');
    }
    if (!(int(c.arc,1,20)||safeId(c.arc)) || !text(c.title,160) || !text(c.object,180) || !text(c.brief) ||
        !text(c.npc,160) || (c.sellerTrust!==undefined&&!FACTIONS.includes(c.sellerTrust)) || !text(c.keepEnding) || !text(c.passEnding) || !int(c.ask,1,15000) || !int(c.value,1,15000))
      error('人物、价格或剧情字段不完整');
    const clues = list(c.clues);
    if (clues.length < 1 || clues.length > 8 || new Set(clues.map(x=>x?.id)).size !== clues.length ||
      clues.some(x=>!record(x)||!safeId(x.id)||!text(x.label,100)||!text(x.detail)||!int(x.impact,0,500)))
      error('线索无效');
    const buyers = list(c.buyers);
    if (buyers.length < 1 || buyers.length > 5 || new Set(buyers.map(b=>b?.id)).size !== buyers.length ||
       buyers.some(b=>!record(b)||!safeId(b.id)||!text(b.name,100)||!text(b.ending)||!int(b.offer,1,18000) ||
        (b.trust!==undefined&&!FACTIONS.includes(b.trust)) || (b.standing!==undefined&&(!b.trust||!int(b.standing,-10,20))) ||
        (b.delta!==undefined&&!int(b.delta,-5,5)) || (b.clue!==undefined&&!clues.some(cl=>cl?.id===b.clue))))
       error('买家无效');
    if (buyers.length && !buyers.some(b=>!b?.clue&&(!b?.trust || (b?.standing??-10)<=0))) error('起始时没有可洽谈买家');
    for (const field of ['keepStanding','passStanding']) if(c[field]!==undefined&&(!record(c[field])||
      Object.entries(c[field]).some(([key,value])=>!FACTIONS.includes(key)||!int(value,-5,5)))) error('结算声望无效');
    if (c.flags!==undefined && (!record(c.flags)||['keep','pass'].some(k=>c.flags[k]!==undefined&&!text(c.flags[k],96))||
      (c.flags?.sell!==undefined&&(!record(c.flags.sell)||Object.entries(c.flags.sell).some(([id,v])=>!buyers.some(b=>b.id===id)||!text(v,96))))))
      error('决定分支无效');
  }
  return errors;
}

// Non-cryptographic compatibility fingerprint; no secrets or competitive authority.
function ruleFingerprint(cases) {
  const sorted = (v)=>Object.entries(v??{}).sort(([a],[b])=>a<b?-1:a>b?1:0);
  const data=JSON.stringify(cases.map(c=>[c.id,c.arc,c.ask,c.sellerTrust??'locals',
    c.clues.map(q=>[q.id,q.impact]),
    c.buyers.map(b=>[b.id,b.offer,b.trust??null,b.standing??null,b.clue??null,b.delta??null]),
    c.requires?[c.requires.flag,c.requires.value]:null,
    sorted(c.flags?.sell),c.flags?.keep??null,c.flags?.pass??null,
    sorted(c.keepStanding),sorted(c.passStanding),
    ...(c.promise?[[c.promise.due,c.promise.reward??0,c.promise.trust??null]]:[])]));
  let hash=14695981039346656037n;
  for(let i=0;i<data.length;i++)hash=BigInt.asUintN(64,(hash^BigInt(data.charCodeAt(i)))*1099511628211n);
  return hash.toString(16).padStart(16,'0');
}

function eligible(caseData,flags) {
  return !caseData.requires || (owns(flags,caseData.requires.flag) && flags[caseData.requires.flag]===caseData.requires.value);
}
function seek(cases, flags, from) {
  for(let i=from;i<cases.length;i++) if(eligible(cases[i],flags)) return i;
  return -1;
}
function endingFor(state) {
  const counts={locals:0,guild:0,outpost:0};
  for(const row of state.history) if(row.action==='sell'&&owns(counts,row.buyerId))counts[row.buyerId]++;
  if(!state.history.some(row=>row.action==='sell'||row.action==='keep') && state.inventory.length)
    return {title:'货架还没清完',story:'当晚不再接新单。仍可打开库房，给暂存的旧物挑个去处。'};
  if(state.history.every(row=>row.action==='pass'))return {title:'空柜也开着',story:'你没有接下旧货，也没有毁约。有人把换班时间留在门缝里，说下次只想找个地方坐一会儿。'};
  if(state.collection.length>0 && state.collection.length>=Math.max(...Object.values(counts)))return {title:'物件记得来处',story:'柜里的纸签写着谁送来、谁可以领走。某个深夜，来客不买东西，把自己的那段故事补在了纸签背面。'};
  if(counts.outpost>counts.locals&&counts.outpost>counts.guild)return {title:'一手可查的账',story:'航史站把各人的名字还给各人的物件。旧记录不再被当成一笔总账，想核对来历的人有门可敲。'};
  if(counts.guild>counts.locals)return {title:'按章交货',story:'各票各账，价格贴在玻璃内侧。商会的夜班人进门先读取货须知，再问这间店为什么不收人的证件作押。'};
  return {title:'柜台对街开',story:'旧物接着跑，有些落到修理台，有些回到原住户手里。账本的最后一栏并不写价，只写谁还能来问。'};
}
function setCase(state,cases,cursor) {
  const c = cases[cursor];
  return {...state, cursor, caseId:c?.id??null, phase:c ? 'intake':'end',
    inspected:[], rounds:0, price:c?.ask??null, accepted:false, lastOffer:null, result:null, ending:c?null:endingFor(state)};
}
export function createGame(cases) {
  const errors=validateCases(cases);
  const s={version:VERSION,catalog:list(cases).map(c=>c?.id??'').join(':'), cursor:-1, caseId:null, phase:'intake',
    ruleFingerprint:errors.length?null:ruleFingerprint(cases), cash:START_CASH, inventory:[], collection:[], inspected:[], rounds:0, price:null, accepted:false,
    reputation:{locals:0,guild:0,outpost:0}, flags:{}, history:[], result:null, lastOffer:null,
    recovery:[], actions:[], errors};
  return errors.length ? {...s,phase:'end'} : setCase(s,cases,seek(cases,s.flags,0));
}
export function currentCase(state,cases) {
  if(!state?.caseId) return null;
  return cases[state.cursor]?.id===state.caseId ? cases[state.cursor] : cases.find(c=>c.id===state.caseId)??null;
}
const fail = (state,message) => ({ok:false,state,message});
const commit = (old,state,message,...action) => {
  if(old.actions.length>=ACTION_LIMIT) return fail(old,'操作记录已满');
  return {ok:true,state:{...state,actions:[...old.actions,action]},message};
};
const baseCase = (state,cases,phase) => !state?.errors?.length && state?.phase===phase ? currentCase(state,cases) : null;

export function counterPrice(state,caseData) {
  if(!caseData) return 0;
  const clueStrength=list(caseData.clues).filter(c=>list(state?.inspected).includes(c.id)).reduce((n,c)=>n+c.impact,0);
  // A plausible assessment may lower the price substantially, but never to zero or below half the ask.
  return Math.max(1,Math.ceil(caseData.ask*.5),caseData.ask-clueStrength);
}

export function offerEstimate(state,caseData) {
  if (!caseData) return {low:0,high:0};
  const floor=counterPrice(state,caseData), margin=Math.max(3,Math.round(caseData.ask*.05));
  return {low:Math.max(1,Math.ceil(caseData.ask*.5),floor-margin),high:Math.min(caseData.ask,floor+margin)};
}
export function caseAvailability(state,caseData,buyer) {
  if(!buyer || (buyer.trust && (state.reputation[buyer.trust]??0)<(buyer.standing??-10))) return false;
  const item=state.inventory.find(x=>x.caseId===caseData?.id);
  const clues=item?.inspected??(caseData?.id===state.caseId?state.inspected:[]);
  return !buyer.clue || clues.includes(buyer.clue);
}
export function buyerOffer(state,_case,buyer) {
  if(!buyer) return 0;
  // Fixed authored bid; reputation influences eligibility and at most 15% of payout.
  const rep=buyer.trust?(state.reputation[buyer.trust]??0):0;
  const percent=bounded(rep * 2,-10,15);
  return Math.max(1,Math.round(buyer.offer*(100+percent)/100));
}

export function inspectClue(state,cases,clueId) {
  const c=baseCase(state,cases,'intake');
  if(!c) return fail(state,'这件货已不在鉴定台上');
  if(state.inspected.length>=MAX_INSPECTIONS) return fail(state,'这单的两个鉴定位都已用完');
  const clue=c.clues.find(x=>x.id===clueId);
  if(!clue || state.inspected.includes(clue.id)) return fail(state,'这条线索不可重复查看');
  return commit(state,{...state,inspected:[...state.inspected,clue.id]},clue.detail,'inspect',clue.id);
}

export function negotiate(state,cases,offer) {
  const c=baseCase(state,cases,'intake');
  if(!c) return fail(state,'现在没有可议价的客户');
  if(state.accepted||state.rounds>=MAX_BARGAINS) return fail(state,'这件货不再接受新报价');
  if(!int(offer,1,c.ask-1)||offer>state.cash) return fail(state,'请出一个低于原价且付得起的整数报价');
  const floor=counterPrice(state,c), accepted=offer>=floor;
  const aggressiveReject=!accepted && offer*100<floor*80;
  const reputation=aggressiveReject ? standing(state.reputation,{[c.sellerTrust??'locals']:-1}) : state.reputation;
  const acceptedDelta=accepted?(offer*100<=c.ask*80?-1:offer*100>=c.ask*95?1:0):0;
  const response=accepted
    ? '对方接受：'+show(offer)+(acceptedDelta<0?'。成交时，过狠的折价会损失 1 点卖方声望。':'')
    : '对方拒绝，原价收购仍可选。'+(aggressiveReject?'压价过低，失去 1 点卖方声望。':'');
  return commit(state,{...state,rounds:state.rounds+1,price:accepted?offer:c.ask,accepted,reputation,
    lastOffer:{offer,accepted,acceptedDelta}},response,'offer',offer);
}
export function canRecover(state,cases) {
  const c=baseCase(state,cases,'intake');
  return !!c&&state.cash<RELIEF_THRESHOLD&&!state.recovery.includes(durationCase(c));
}
export function acceptRecovery(state,cases) {
  if(!canRecover(state,cases)) return fail(state,'目前不符合周转补助条件');
  const arc=durationCase(currentCase(state,cases));
  return commit(state,{...state,cash:state.cash+RELIEF_AMOUNT,recovery:[...state.recovery,arc]},
    '账房给了 '+show(RELIEF_AMOUNT)+' 周转补助，本章不能重复领取。','relief');
}
export function acquire(state,cases) {
  const c=baseCase(state,cases,'intake');
  if(!c) return fail(state,'这件货现在不可收购');
  if(state.cash<state.price) return fail(state,'营运币不够。可以先议价、搁起旧货或放弃本单。');
  if(state.inventory.length>=STOCK_LIMIT) return fail(state,'货架满了，先处理一件暂存的货，或放弃本单。');
  const item={caseId:c.id,object:c.object,title:c.title,art:c.art,price:state.price,stored:false,
    inspected:[...state.inspected],rounds:state.rounds};
  const sellerDelta=state.accepted?(state.lastOffer?.acceptedDelta??0):1;
  const reputation=standing(state.reputation,{[c.sellerTrust??'locals']:sellerDelta});
  return commit(state,{...state,phase:'held',cash:state.cash-state.price,reputation,inventory:[...state.inventory,item]},
    c.acquireEnding??('已收购，支出 '+show(state.price)+'。'),'acquire');
}

const standing = (old,delta={}) => Object.fromEntries(FACTIONS.map(k=>[
  k,finishRep(old[k]+(int(delta[k],-5,5)?delta[k]:0)),
]));
function finishCase(state,c,item,buyer,active) {
  const isSale=!!buyer;
  const type=isSale?'sell':item?'keep':'pass';
  const proceeds=isSale?buyerOffer(state,c,buyer):0;
  const flag=isSale?c.flags?.sell?.[buyer.id]:c.flags?.[type];
  const reputation=isSale&&buyer.trust ?
    standing(state.reputation,{[buyer.trust]:buyer.delta??1}) : standing(state.reputation,c[type+'Standing']);
  const result={caseId:c.id,arc:c.arc,title:c.title,object:c.object,art:c.art,action:type,
    ...(buyer?{buyerId:buyer.id,buyerName:buyer.name}:{}),
    paid:item?.price??0,revenue:proceeds,cashDelta:proceeds-(item?.price??0),
    story:buyer?.ending??c[type+'Ending'],
    inspected:active?[...state.inspected]:[...(item?.inspected??[])],
    rounds:active?state.rounds:(item?.rounds??0),
  };
  return {...state,
    phase:active?'result':state.phase, result,
    cash:state.cash+proceeds,
    flags:flag===undefined?state.flags:{...state.flags,[c.id]:flag}, reputation,
    inventory:item?state.inventory.filter(x=>x.caseId!==item.caseId):state.inventory,
    collection:type==='keep'?[...state.collection,{caseId:c.id,title:c.title,object:c.object,art:c.art,ending:c.keepEnding}]:state.collection,
    history:[...state.history,result],
  };
}
export function passCase(state,cases) {
  const c=baseCase(state,cases,'intake');
  if(!c) return fail(state,'只能在收购前婉拒本单');
  const final=finishCase(state,c,null,null,true);
  return commit(state,final,final.result.story,'pass');
}
export function stash(state,cases) {
  const c=baseCase(state,cases,'held');
  if(!c||!state.inventory.some(x=>x.caseId===c.id&&!x.stored)) return fail(state,'现在没有可暂存的货');
  const result={caseId:c.id,arc:c.arc,title:c.title,object:c.object,art:c.art,action:'store',
    cashDelta:-state.price,paid:state.price,revenue:0,story:'留在货架上，之后可以再找买家或留下。'};
  const inventory=state.inventory.map(x=>x.caseId===c.id?{...x,stored:true,inspected:[...state.inspected],rounds:state.rounds}:x);
  return commit(state,{...state,inventory,phase:'result',result},result.story,'stash');
}
/** Reserve an acquired object against one later, authored commission. */
export function reservePromise(state,cases) {
  const c=baseCase(state,cases,'held');
  const item=c&&state.inventory.find(x=>x.caseId===c.id&&!x.stored);
  if(!c?.promise||!item) return fail(state,'这件物品没有可接受的保留委托');
  const p=c.promise;
  const result={caseId:c.id,arc:c.arc,title:c.title,object:c.object,art:c.art,action:'promise',
    dueCaseId:p.due,dueTitle:cases.find(target=>target.id===p.due)?.title??'',promiseLabel:p.label,reservedValue:item.price,
    paid:0,revenue:0,cashDelta:0,story:p.intro,inspected:[...item.inspected],rounds:item.rounds};
  const inventory=state.inventory.map(x=>x===item?{...x,stored:true,promise:{due:p.due,label:p.label}}:x);
  return commit(state,{...state,inventory,phase:'result',result,history:[...state.history,result]},p.intro,'promise');
}

function settlePromises(state,cases,due) {
  const waiting=state.inventory.filter(item=>item.promise?.due===due?.id);
  if(!waiting.length) return 'settlements' in state ? {...state,settlements:[]} : state;
  let next={...state,settlements:[]};
  for(const item of waiting){
    const c=cases.find(candidate=>candidate.id===item.caseId);
    if(!c?.promise)continue;
    const p=c.promise,fee=p.reward??0,repayment=item.price,revenue=repayment+fee;
    const receipt={caseId:c.id,arc:c.arc,title:c.title,object:c.object,art:c.art,action:'return',
      dueCaseId:p.due,dueTitle:due.title,promiseLabel:p.label,paid:item.price,repayment,fee,revenue,cashDelta:fee,
      story:p.fulfilled,inspected:[...item.inspected],rounds:item.rounds};
    next={...next,settlements:[...next.settlements,receipt],history:[...next.history,receipt],
      flags:{...next.flags,[c.id]:PROMISE_FLAGS.kept},inventory:next.inventory.filter(x=>x!==item),
      cash:next.cash+revenue,reputation:p.trust?standing(next.reputation,{[p.trust]:2}):next.reputation};
  }
  return next;
}

export function dispose(state,cases,buyerId,caseId=state.caseId,confirmBreach=false) {
  const item=state.inventory.find(x=>x.caseId===caseId);
  const c=item?cases.find(x=>x.id===item.caseId):null;
  const active=!!c&&state.phase==='held'&&state.caseId===c.id&&!item.stored;
  if(!c||(!active&&!(item.stored&&['intake','end'].includes(state.phase)))) return fail(state,'这件货现在不可处理');
  const buyer=buyerId==='keep'?null:c.buyers.find(b=>b.id===buyerId);
  if(buyerId!=='keep'&&(!buyer||!caseAvailability(state,c,buyer))) return fail(state,'这位买家还不愿收这件货');
  if(item.promise && confirmBreach!==true)return fail(state,'这件旧物已经答应留给别人。提前处置会毁约，请再次确认。');
  if(!item.promise && confirmBreach===true)return fail(state,'这件旧物没有在等到期委托。');
  let final=finishCase(state,c,item,buyer,active);
  if(item.promise){
    const p=c.promise,r=final.result;
    const result={...r,action:'breach',disposition:r.action,dueCaseId:p.due,promiseLabel:p.label,
      story:p.broken+' '+r.story};
    final={...final,result,history:[...final.history.slice(0,-1),result],
      flags:{...final.flags,[c.id]:PROMISE_FLAGS.broken},
      reputation:p.trust?standing(final.reputation,{[p.trust]:-2}):final.reputation};
  }
  if(final.phase==='end')final.ending=endingFor(final);
  return commit(state,final,final.result.story,item.promise?'breach':'dispose',buyerId,c.id);
}

export function advanceCase(state,cases) {
  if(state.phase!=='result') return fail(state,'先把当前案件处理完');
  const cursor=seek(cases,state.flags,state.cursor+1);
  const next=setCase(settlePromises(state,cases,cases[cursor]),cases,cursor);
  const paid=next.settlements?.length;
  return commit(state,next,paid ? next.settlements.map(item=>item.story).join(' ') :
    next.caseId?'下一位客人到了。':'暂时没有新客人。你仍可处理暂存货物。','next');
}

export function summary(state,cases) {
  const done=new Set(state.history.map(x=>x.caseId)).size, stored=state.inventory.filter(x=>x.stored).length;
  return {
    done, total:cases.length, stored, inventory:state.inventory.length, cash:state.cash,
    promises:state.inventory.filter(x=>x.promise).length, fulfilled:state.history.filter(x=>x.action==='return').length,
    broken:state.history.filter(x=>x.action==='breach').length,
    kept:state.collection.length, sold:state.history.filter(x=>x.action==='sell'||x.disposition==='sell').length,
    passed:state.history.filter(x=>x.action==='pass').length,
    profit:state.history.reduce((acc,x)=>acc+x.cashDelta,0),
    factionNames:FACTION_NAMES, remainingInspections:Math.max(0,MAX_INSPECTIONS-state.inspected.length), remainingBargains:Math.max(0,MAX_BARGAINS-state.rounds),
    recoveryAvailable:canRecover(state,cases), chapter:currentCase(state,cases)?.arc??null,
    stockLimit:STOCK_LIMIT, finished:state.phase==='end', ending:state.ending??null,
  };
}

const arity=Object.freeze({inspect:1,offer:1,relief:0,acquire:0,pass:0,stash:0,promise:0,dispose:2,breach:2,next:0});
function replay(state,cases,action){
  if(!Array.isArray(action)||typeof action[0]!=='string'||!owns(arity,action[0])||action.length!==arity[action[0]]+1)return null;
  const [type,a,b]=action;
  switch(type){
    case 'inspect': return safeId(a)?inspectClue(state,cases,a):null;
    case 'offer': return int(a,1,15000)?negotiate(state,cases,a):null;
    case 'relief': return acceptRecovery(state,cases);
    case 'acquire': return acquire(state,cases);
    case 'pass': return passCase(state,cases);
    case 'stash': return stash(state,cases);
    case 'promise': return reservePromise(state,cases);
    case 'dispose': return safeId(a)&&safeId(b)?dispose(state,cases,a,b):null;
    case 'breach': return safeId(a)&&safeId(b)?dispose(state,cases,a,b,true):null;
    case 'next': return advanceCase(state,cases);
  }
  return null;
}

/**
 * Replaying an extension marker uses the historical visible prefix for each
 * action, so an old "end of campaign" event never silently picks a new case.
 * Old IDs must remain in the same order. Repriced/reordered histories require
 * an explicit migration from the publisher, not silent approximate replay.
 */
function extendCatalog(state,cases,originLength,targetLength,priorKey=null){
  if(!int(targetLength,originLength+1,cases.length)||state.actions.length>=ACTION_LIMIT)return null;
  const key = ruleFingerprint(cases.slice(0,targetLength));
  if(priorKey!==null && priorKey!==key)return null;
  const grown={...state,actions:[...state.actions,['extend',targetLength,key]]};
  if(state.phase!=='end')return grown;
  const next=seek(cases.slice(0,targetLength),state.flags,originLength);
  return next<0?grown:setCase(grown,cases,next);
}

/** Rebuild instead of trusting cash, standings, derived history, flags or result passed in by a save. */
export function restoreGame(raw,cases) {
  const fresh=createGame(cases);
  if(!raw||fresh.errors.length)return fresh;
  if(typeof raw==='string'){
    if(raw.length>2_000_000)return {...fresh,restoreWarning:'存档太大，已开新账本。'};
    try{raw=JSON.parse(raw)}catch{return {...fresh,restoreWarning:'存档无法读取，已开新账本。'};}
  }
  const original=typeof raw?.catalog==='string'&&raw.catalog.length<MAX_CASES*66 ? raw.catalog.split(':') : [];
  if(!record(raw)||raw.version!==VERSION||!original.length||original.length>cases.length||
      original.some((id,i)=>cases[i].id!==id)||!Array.isArray(raw.actions)||raw.actions.length>ACTION_LIMIT)
    return {...fresh,restoreWarning:'存档版本或案件清单不匹配，需要迁移。'};
  let visible=original.length;
  let state=createGame(cases.slice(0,visible));
  if(raw.ruleFingerprint!==undefined&&raw.ruleFingerprint!==state.ruleFingerprint)
    return {...fresh,restoreWarning:'既有案件的交易规则已变化，需要迁移存档。'};
  const recoverPartial=(message)=>({...((cases.length>visible&&extendCatalog(state,cases,visible,cases.length))||state),
    restoreWarning:message});
  for(const action of raw.actions){
    if(Array.isArray(action)&&action[0]==='extend'){
      const extension=action.length===2?extendCatalog(state,cases,visible,action[1]):
        action.length===3&&typeof action[2]==='string' ? extendCatalog(state,cases,visible,action[1],action[2]) : null;
      if(!extension)return recoverPartial('章节追加记录无效或规则已变化，已恢复到最后一条有效记录。');
      visible=action[1];state=extension;continue;
    }
    const out=replay(state,cases.slice(0,visible),action);
    if(!out?.ok)return recoverPartial('存档后段无效，已恢复到最后一条有效记录。');
    state=out.state;
  }
  if(cases.length>visible){
    return extendCatalog(state,cases,visible,cases.length) ??
      {...state,restoreWarning:'旧账本已保存，但记录已满，暂不能追加新篇。'};
  }
  return state;
}

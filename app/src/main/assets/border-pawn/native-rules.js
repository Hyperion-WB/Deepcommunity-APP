// Pure game rules adapter. This is evaluated in an isolated JS process with no DOM,
// app objects, cookies, network or untrusted script inputs. Compose owns all rendering.
import {NETWORK_KEYS} from './shop-network-engine.js';
import {CAREER_KEYS} from './shop-career-engine.js';
import {SHELF_KEYS} from './shop-shelf-engine.js';
import {RETURNING_KEYS} from './shop-returning-engine.js';
import {SEQUEL_KEYS} from './shop-sequel-engine.js';
import {ROUTE_KEYS} from './shop-route-engine.js';
import {PRESSURE_KEYS} from './shop-pressure-engine.js';
import {SHOP_CATALOG} from './shop-content.js';
import {SHOP_JOBS,SHOP_EVENTS} from './shop-contracts.js';
import {NETWORK_STOPS,NETWORK_BRANCHES,NETWORK_RECIPES,NETWORK_ITEMS} from './shop-network-content.js';
import {createShop,restoreShop,getShopView,applyShopAction,serializeShop} from './shop-engine.js';
import {ARCS,CASES,GUEST_ARCS,GUEST_CASES} from './content.js';
import {createGame,restoreGame,currentCase,inspectClue,negotiate,acquire,passCase,dispose,acceptRecovery,summary,offerEstimate,buyerOffer,caseAvailability,advanceCase,stash,reservePromise} from './engine.js';
import {NIGHT_CATALOG} from './night-catalog.js';
import {createNightGame,restoreNightGame,getNightView,performNightAction,nightWeekKey,listNightWeeks,receiptText} from './night-season.js';
import {WARES} from './stall-stock.js';
import {loadStall,lineup,rotate,settle,weekly,weeklyWare,weekLabel,receipt} from './stall.js';
const catalog={...SHOP_CATALOG,careerEnabled:true,shelfEnabled:true,returningEnabled:true,sequelEnabled:true,jobs:SHOP_JOBS,events:SHOP_EVENTS,network:{stops:NETWORK_STOPS,branches:NETWORK_BRANCHES,recipes:NETWORK_RECIPES,items:NETWORK_ITEMS}};
const storyMode=m=>m==='story'||m==='guest';
const nightMode=m=>m==='night-story'||m==='night-roam'||m==='weekly';
const option=(type,label,fields={})=>({type,label,...fields});
let selected=null,state=null,rawState=null,pending=null;
const shopActionFields={
  inspect_offer:['id','clueId'],buy:['id','quoteRev'],stock_inspect:['id','clueId'],display:['id','price'],unlist:['id'],repair:['id'],hold:['id'],dispose:['id'],sell:['id','customerId','ask','quoteRev'],
  pay_arrears:['amount'],unlock:['id'],accept_job:['id'],fulfill_job:['id','stockId'],choose_event:['id','choiceId'],close_day:[],next_day:[],side_work:[],start_work:['id'],
  trade_sign:['id'],trade_seal:['id'],trade_release:['id'],trade_shade:['id','quoteRev'],trade_mislabel:['id','quoteRev'],trade_claim:['id'],
  ...NETWORK_KEYS,...CAREER_KEYS,...SHELF_KEYS,...RETURNING_KEYS,...SEQUEL_KEYS,...ROUTE_KEYS,...PRESSURE_KEYS,
};
function projectShop(v) {
  const n=v.network, disabled=v.phase!=='open';
  if(n){
    if(n.chart&&!n.chart.open)n.chart.options=[option('network_chart','领外堤航图',{id:n.chart.id,disabled:disabled||!!n.chart.reason,reason:n.chart.reason})];
    for(const stop of n.stops){
      stop.options=stop.visited?
        stop.hasRouteEvent&&!stop.selectedChoice?stop.choices.map(c=>option('network_route_choice',c.label,{id:stop.id,choiceId:c.id,cost:c.cost,detail:c.detail,disabled:disabled||c.disabled,reason:c.reason})):[]
        :[option('network_visit','前往'+stop.name,{id:stop.id,cost:stop.cost,disabled:disabled||stop.disabled||n.visitsLeft<=0,reason:stop.reason})];
    }
    for(const b of n.branches){
      b.options=b.open?(b.canPause?[option('network_pause','暂停营业',{id:b.id,disabled})]:[]):
        [option('network_open','开设'+b.name,{id:b.id,cost:b.cost,disabled:disabled||b.disabled,reason:b.reason})];
      b.available=b.available.map(l=>({...l,options:[option('network_send','从总店调入',{id:b.id,stockId:l.id,disabled:disabled||l.disabled,reason:l.reason})]}));
      b.listed=b.listed.map(l=>({...l,options:[
        option('network_sale','在此成交',{id:b.id,stockId:l.id,quoteRev:v.revision,proceeds:l.offer,disabled:disabled||!l.canSell,reason:l.reason}),
        option('network_return','撤回总店',{id:b.id,stockId:l.id,disabled:disabled||!l.canReturn,reason:l.returnReason}),
        ...l.relays.map(t=>option('network_relay','直送：'+t.name,{id:b.id,stockId:l.id,targetId:t.id,cost:t.fee,disabled:disabled||t.disabled,reason:t.reason})),
      ]}));
      if(b.replenishment?.plan)b.replenishment.options=[option('network_restock_cancel','取消固定补货单',{id:b.id,disabled})];
      else if(b.replenishment?.candidates?.length)b.replenishment.options=b.replenishment.candidates.flatMap(l=>Array.from({length:b.capacity},(_,i)=>i+1).map(i=>
        option('network_restock_set','补货：'+l.name+' · '+i+' 格',{id:b.id,stockId:l.id,targetId:'target-'+i,disabled:disabled||!!b.replenishment.reason,reason:b.replenishment.reason})));
      if(b.staff?.assignment)b.staff.options=[option('network_staff_cancel','撤下员工值班单',{id:b.id,disabled})];
      b.staff.options=[...(b.staff.options??[]),...b.staff.candidates.filter(c=>c.id).flatMap(c=>b.staff.targets.map(i=>
        option('network_staff_set','员工补货：'+(c.name??c.label??c.id)+' · '+i+' 格',{id:b.id,stockId:c.id,targetId:'target-'+i,disabled:disabled||b.staff.disabled,reason:b.staff.reason})))];
    }
    for(const recipe of n.recipes)recipe.options=recipe.choices.slice(0,16).map(c=>option('network_make','整备 · '+c.names.join('、'),{
      id:recipe.id,lotIds:c.stockIds,costParts:recipe.parts,disabled:disabled||c.disabled,reason:c.reason,
    }));
  }
  return v;
}
function view(){
  const {mode,slot,week}=selected;
  if(mode==='shop') return projectShop(getShopView(state,catalog));
  if(storyMode(mode)){
    const cases=mode==='guest'?GUEST_CASES:CASES, c=currentCase(state,cases), stats=summary(state,cases), options=[];
    if(c&&state.phase==='intake'){
      for(const q of c.clues??[]) options.push(option('inspect',q.label,{id:q.id,detail:state.inspected.includes(q.id)?q.detail:null,disabled:state.inspected.includes(q.id)||!stats.remainingInspections}));
      const est=offerEstimate(state,c);
      options.push(option('offer','试探报价',{input:'amount',amount:est?.low??Math.max(1,state.price-1),min:1,max:15000,disabled:!stats.remainingBargains}));
      options.push(option('acquire','按当前报价收下',{cost:state.price,disabled:state.cash<state.price}),option('pass','婉拒来客'));
      if(stats.recoveryAvailable)options.push(option('relief','领周转安置'));
    }
    if(c&&state.phase==='held'){
      for(const b of c.buyers??[])options.push(option('dispose',b.name,{id:b.id,proceeds:buyerOffer(state,c,b),disabled:!caseAvailability(state,c,b),detail:b.note}));
      options.push(option('stash','收进库房'),option('promise','留作寄存承诺'));
    }
    if(c&&state.phase==='result')options.push(option('next','迎接下一位来客'));
    const archive=state.inventory.map(x=>{
      const item=cases.find(a=>a.id===x.caseId); const choices=(item?.buyers??[]).map(b=>option(x.promise?'breach':'dispose',b.name,{id:b.id,caseId:x.caseId,proceeds:buyerOffer(state,item,b),disabled:!caseAvailability(state,item,b),detail:x.promise?'这会影响已作出的承诺。':b.note}));
      return {id:x.caseId,name:item?.object??'库房存货',options:choices};
    });
    const arc=(mode==='guest'?GUEST_ARCS:ARCS).find(a=>a.id===c?.arc);
    const advisor=c?{caseId:c.id,phase:['held','result'].includes(state.phase)?'decision':state.rounds>0||state.inspected.length>=2?'negotiation':'inspection',evidence:(c.clues??[]).map(q=>q.id).filter(id=>state.inspected.includes(id)).slice(0,4),title:c.object??c.title}:null;
    return {...stats,advisor,title:arc?.title,brief:arc?.brief,phase:state.phase,scene:c?{name:c.object??c.title,seller:c.npc,description:c.brief,art:c.item?.art??c.art,condition:c.item?.condition,price:state.price}:null,history:state.history,archive,options,result:state.result,warning:state.restoreWarning};
  }
  if(nightMode(mode)){
    const v=getNightView(state,NIGHT_CATALOG);
    // Hidden clues and buyer truth remain out of the inspected evidence panel.
    if(v.scene?.clues) v.scene={...v.scene,clues:v.scene.clues.filter(q=>v.inspected?.some(i=>i===q.id||i?.id===q.id))};
    v.options=(v.options??[]).map(o=>o.type==='offer'?{...o,input:'amount',amount:Math.max(1,v.estimate?.low??1),min:1,max:Math.max(1,o.max??v.price-1)}:o);
    return {...v,receipt:mode==='weekly'?receiptText(state):null,warning:state.restoreWarning,weeks:listNightWeeks(NIGHT_CATALOG,Date.now(),52).filter(w=>(w.key??w.weekKey)>='2026-12-14')};
  }
  const wk=weekly(), row=(w,shared=false)=>{
    const names={resale:'转卖',restore:'修复寄售',return:'还给失主',pass:'不收这件'};
    const done=shared?state.week?.id===wk:!!state.deals[w.id];
    const actions=done?[]:Object.entries(names).filter(([kind])=>!shared||kind!=='pass').flatMap(([kind,label])=>{
      const common={id:w.id,kind,asked:true,provenance:true,...(shared?{week:wk}:{})};
      return [option('sell_stall',label,common),...(!shared&&state.credits>0&&kind!=='pass'?[option('sell_stall',label+' · 用一张摊票',{...common,barter:true})]:[])];
    });
    return {...w,options:actions,record:shared?state.week?.record:state.deals[w.id]};
  };
  return {cash:state.silver,title:'老鲲杂货摊',brief:'摊票 '+state.credits+' · 第 '+(state.round+1)+' 轮',offers:lineup(state.round).map(w=>row(w)),shared:row(weeklyWare(wk),true),receipt:state.week?.id===wk?receipt(wk,state.week.record):null,options:[option('rotate_stall','换下一批摊货',{disabled:rotate(state)===state})]};
}
function invoke(a){
  const mode=selected.mode;
  if(mode==='shop'){
    const keys=shopActionFields[a.type];
    if(!keys)return {ok:false,message:'这是无效的柜台操作。'};
    return applyShopAction(state,catalog,{type:a.type,...Object.fromEntries(keys.filter(k=>a[k]!==undefined).map(k=>[k,a[k]]))});
  }
  if(nightMode(mode))return performNightAction(state,NIGHT_CATALOG,a);
  if(storyMode(mode)){
    const cases=mode==='guest'?GUEST_CASES:CASES;
    switch(a.type){
      case 'inspect': return inspectClue(state,cases,a.id);
      case 'offer': return negotiate(state,cases,a.amount);
      case 'relief': return acceptRecovery(state,cases);
      case 'acquire': return acquire(state,cases);
      case 'pass': return passCase(state,cases);
      case 'stash': return stash(state,cases);
      case 'promise': return reservePromise(state,cases);
      case 'dispose': case 'breach': return dispose(state,cases,a.id,a.caseId,a.type==='breach');
      case 'next': return advanceCase(state,cases);
    }
  }
  if(mode==='stall'){
    const next=a.type==='rotate_stall'?rotate(state):a.type==='sell_stall'?settle(state,a):null;
    if(next&&next!==state)return {ok:true,state:next,message:'这笔已记入摊主账簿。'};
  }
  return {ok:false,message:'当前不能办理这笔。'};
}
globalThis.pawnNative = {
  open({mode,slot,raw,seed,week}){
    selected={mode,slot,week:week??nightWeekKey(Date.now())};
    pending=null;rawState=raw??null;
    if(mode==='shop')state=restoreShop(raw,catalog,{seed:'shop-room-'+(slot-1)});
    else if(storyMode(mode)){
      const cases=mode==='guest'?GUEST_CASES:CASES;
      state=raw?restoreGame(raw,cases):createGame(cases);
    }else if(nightMode(mode)){
      const opts={mode:mode.replace('night-',''),seed,...(mode==='weekly'?{weekKey:selected.week}:{})};
      state=raw?restoreNightGame(raw,NIGHT_CATALOG,opts):createNightGame(NIGHT_CATALOG,opts);
      state=state?.state??state;
    }else if(mode==='stall')state=loadStall(raw);
    else throw Error('未知的柜台');
    const v=view(); if(v.ledger)v.ledger=v.ledger.slice(-100);if(v.receipts)v.receipts=v.receipts.slice(-30);return JSON.stringify({view:v});
  },
  // Candidates do not modify live rules state until Android has durably written the ledger.
  commit(){if(!pending)throw Error('no pending action');state=pending;pending=null;return 'ok';},
  propose(action){
    if(rawState&&state?.restoreWarning)return JSON.stringify({message:state.restoreWarning});
    const out=invoke(action);
    if(!out?.ok)return JSON.stringify({message:out?.message??'当前不能办理这笔。'});
    const previous=state;pending=out.state;
    try{
      state=out.state;
      const v=view(); if(v.ledger)v.ledger=v.ledger.slice(-100);if(v.receipts)v.receipts=v.receipts.slice(-30);return JSON.stringify({view:v,save:selected.mode==='shop'?serializeShop(state):JSON.stringify(state),message:out.message});
    }finally{state=previous;}
  },
};

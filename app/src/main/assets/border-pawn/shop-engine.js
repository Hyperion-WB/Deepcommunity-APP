import {PRESSURE_KEYS,PRESSURE_VERSION,PRESSURE_CHAIN_VERSION,hasChainAction,applyPressure,closePressure,nextPressure,pressureClients,pressureOffers,pressureDemand,pressureView} from './shop-pressure-engine.js';
import {ROUTE_KEYS,SHOP_ROUTE_VERSION,applyRoute,nextRoute,routeEnabled,routeOffers,routeView,reconcileRouteStock} from './shop-route-engine.js';
import {SEQUEL_VERSION,SEQUEL_KEYS,sequelErrors,sequelShift,sequelView,sequelFollowups,rememberSequelSale,applySequel} from './shop-sequel-engine.js';
import {RETURNING_KEYS,RETURNING_VERSION,applyReturning,returningOffers,returningBuyers,recordReturningSale,returningView} from './shop-returning-engine.js';
import {SHELF_KEYS,shelfView,shelfFirstFor,applyShelf} from './shop-shelf-engine.js';
import {CAREER_KEYS,newCareer,careerRent,applyCareer,nextCareer,careerView} from './shop-career-engine.js';
import {NETWORK_KEYS,networkErrors,networkFingerprint,newNetwork,extraSourceOffers,networkRent,afterNetworkDay,applyNetwork,networkView} from './shop-network-engine.js';
// Border Pawn persistent storefront. Authored queue, deterministic rules, no outside economy.
export const SHOP_VERSION=1;
// Increment when chartered port access, vendor pricing or route economics change.
const NETWORK_CHART_RULES=1;
const needsNetworkChartRules=a=>Array.isArray(a)&&(a[0]==='network_chart'||a[0]==='network_route_choice');
export const SHOP_MAX_DAYS=96;
export const SHOP_MAX_ACTIONS=3500;
const STOCK_BASE=5, DISPLAY_BASE=2;
const LEDGER_LIMIT=72, EXPOSURE_DAYS=4, CASH_MAX=100_000, COMPACT_LIMIT=390*1024;
const FACTIONS=['locals','guild','outpost'];
const PROVENANCE=new Set(['clear','missing','disputed','unverified']);
const OWN=(o,k)=>Object.prototype.hasOwnProperty.call(o,k);
const ls=x=>Array.isArray(x)?x:[];
const obj=x=>x!==null&&typeof x==='object'&&!Array.isArray(x);
const int=(v,a,b)=>Number.isSafeInteger(v)&&v>=a&&v<=b;
const id=s=>typeof s==='string'&&s.length<=132&&/^[a-z0-9][a-z0-9_-]*$/i.test(s)&&!['constructor','prototype'].includes(s);
const str=(v,n=3000)=>typeof v==='string'&&v.length>0&&v.length<=n;
const cap=(n,lo,hi)=>Math.min(hi,Math.max(lo,n));
const at=(n,fallback)=>Number.isSafeInteger(n)?n:fallback;
const hash=(s)=>{let h=2166136261;for(let i=0;i<s.length;i++){h^=s.charCodeAt(i);h=Math.imul(h,16777619);}return h>>>0;};
const rand=(s,n)=>hash(s)%n;
const itemKey=(c)=>c.itemId??c.item;
const dist=(d,id)=>ls(d).find(x=>x.id===id);
const notes={locals:'街坊',guild:'商会',outpost:'档案站'};
const rankState={verified:'clear',clean:'clear',uncertain:'unverified',unknown:'unverified',missing:'missing',disputed:'disputed',clear:'clear',unverified:'unverified'};
const pstate=(d)=>OWN(rankState,d)?rankState[d]:'unverified';
const money=n=>n+' 营运银';
const dayTag=(day,key)=>'d'+day+'-'+key;
const rep=(s,key)=>OWN(s.reputation,key)?s.reputation[key]:0;
const wants=(customer,item)=>!customer.wants.length||customer.wants.includes(item.category)||customer.wants.includes(item.id);
const DEFAULT_UNLOCKS=Object.freeze([
  {id:'expansion',label:'扩货架并增加一个展示位',day:2,cost:105,detail:'库位加三格，展示位加一格。已取得的货物不会移除。'},
  {id:'workbench',label:'开放修理台',day:3,cost:85,detail:'用内部零件做有条件的修整，也可能使原貌溢价下降。'},
  {id:'channel',label:'开第二条出货渠道',day:7,cost:145,detail:'增加一位偏好已核旧物的委托收货人。'},
]);
export function validateShopCatalog(raw){
  const items=ls(raw?.items??raw?.SHOP_ITEMS), days=ls(raw?.days??raw?.SHOP_DAYS), jobs=ls(raw?.jobs??raw?.SHOP_JOBS),
    events=ls(raw?.events??raw?.SHOP_EVENTS);
  const errors=[], seen=new Set();
  if(!items.length||items.length>300||!days.length||days.length>160)return ['缺少每日排班或物品目录'];
  for(const x of items){
    if(!obj(x)||!id(x.id)||seen.has(x.id)||!str(x.name,180)||!id(x.category)||!int(x.base,1,20000)){errors.push('物品信息、标识或基价无效');continue;}
    seen.add(x.id);
    const clues=ls(x.clues);
    if(clues.length>12||new Set(clues.map(q=>q?.id)).size!==clues.length||clues.some(q=>!obj(q)||!id(q.id)||!str(q.label,120)||!str(q.detail)))
      errors.push(x.id+'：线索无效');
    if(x.repair&&(!int(x.repair.parts,1,8)||!int(x.repair.delta,-9000,9000)))errors.push(x.id+'：修理数据无效');
  }
  const shifts=new Set();
  for(const d of days){
    if(!obj(d)||!id(d.id)||shifts.has(d.id)||!str(d.title,200)){errors.push('排班标题或标识无效');continue;}
    shifts.add(d.id);
    for(const k of ['offers','customers']){
      const xs=ls(d[k]);
      if(xs.length>20||new Set(xs.map(q=>q?.id)).size!==xs.length||xs.some(q=>!obj(q)||!id(q.id)||
        (k==='offers'&&(!seen.has(itemKey(q))||(q.ask!==undefined&&!int(q.ask,1,20000))))||
        (k==='customers'&&(!str(q.name,180)||(q.budget!==undefined&&!int(q.budget,0,25000))))))errors.push(d.id+'：'+k+'无效');
    }
    if(d.rent!==undefined&&!int(d.rent,0,500))errors.push(d.id+'：房租无效');
  }
  for(const x of items)if(x?.workshop){
    const w=x.workshop;
    if(!obj(w)||!int(w.parts,1,8)||!int(w.delta,-1000,1000)||
      (w.outputItemId!==undefined&&!seen.has(w.outputItemId)))errors.push(x.id+'：隔班整备工序无效');
  }
  for(const xs of [jobs,events])if(xs.length>100||new Set(xs.map(x=>x?.id)).size!==xs.length||xs.some(x=>!obj(x)||!id(x.id)||!str(x.title,180)))
    errors.push('委托或事件标识无效');
  return [...errors,...networkErrors(raw?.network,items),...(raw?.sequelEnabled===true?sequelErrors([...items,...ls(raw?.network?.items)]):[])];
}

function catalog(raw){
  const legacyItems=ls(raw?.items??raw?.SHOP_ITEMS);
  const items=[...legacyItems,...ls(raw?.network?.items)];
  return {legacyItems,items,routesEnabled:routeEnabled(raw,items),pressureEnabled:raw?.careerEnabled===true,network:raw?.network,careerEnabled:raw?.careerEnabled===true,shelfEnabled:raw?.shelfEnabled===true,returningEnabled:raw?.returningEnabled===true,sequelEnabled:raw?.sequelEnabled===true,days:ls(raw?.days??raw?.SHOP_DAYS),jobs:ls(raw?.jobs??raw?.SHOP_JOBS),
    events:ls(raw?.events??raw?.SHOP_EVENTS),unlocks:ls(raw?.unlocks).length?raw.unlocks:DEFAULT_UNLOCKS,
    initialCash:cap(at(raw?.initialCash??raw?.startingCash,480),40,5000),initialParts:cap(at(raw?.initialParts,2),0,12)};
}
function rulesKey(d){
  const evidence=(q)=>[q.id,q.evidence??null,q.discount??null];
  const preference=q=>[q.id,q.faction??null,q.wants??[],q.budget??null,q.requiresRep??null,q.requiresEvidence??null,q.minValue??null,q.preserve??false];
  const offer=q=>[q.id,itemKey(q),q.faction??null,q.ask??null,q.requiresRep??null];
  return hash(JSON.stringify([d.initialCash,d.initialParts,d.legacyItems.map(x=>[x.id,x.category,x.base,pstate(x.provenance),
    ls(x.clues).map(evidence),x.repair?[x.repair.parts,x.repair.delta]:null,
    x.workshop?[x.workshop.parts,x.workshop.delta,x.workshop.outputItemId??null]:null]),
    d.days.map(x=>[x.id,x.rent??null,x.demand??{},x.audit?[(x.audit===true?{}:x.audit).threshold??null,(x.audit===true?{}:x.audit).strict===true]:null,
      ls(x.offers).map(offer),ls(x.customers).map(preference),ls(x.events)]),
    d.jobs.map(x=>[x.id,x.duration,x.every,x.offset,x.days,x.requires,x.reward,x.expired]),
    d.events.map(x=>[x.id,x.every,x.offset,x.days,x.requires,ls(x.choices).map(y=>[y.id,y.effect])]),
    d.unlocks.map(x=>[x.id,x.day,x.cost])
  ])).toString(16).padStart(8,'0');
}
function shiftOf(data,day,s){return (data.sequelEnabled&&s?sequelShift(s):null)??data.days[(day-1)%data.days.length]??{};}
const baseDaily=(openingCash=0)=>({openingCash,revenue:0,expenses:0,trades:0,purchases:0,repairs:0,work:0,notes:[]});
const categoryName=x=>({utility:'日用',parts:'维修零件',archive:'旧档档件',novelty:'梗物'})[x]??x;
function knownFrom(status,evidence){
  return OWN(rankState,evidence)?pstate(evidence):status;
}
function sum(values){return values.reduce((n,v)=>n+v,0);}
const safeSeed=v=>typeof v==='string'?v.slice(0,96):Number.isSafeInteger(v)?String(v):'第七码头';
const fmtAmount=(n)=>Number.isSafeInteger(n)?n:0;
function boundedRep(s,faction,delta){
  if(!id(faction)||!int(delta,-10,10)||!delta)return s.reputation;
  return {...s.reputation,[faction]:cap(rep(s,faction)+delta,-20,30)};
}
function track(s,data,action,message,patch={},economics={}){
  const actionBytes=s.actionBytes+JSON.stringify(action).length+1;
  if(s.actions.length>=SHOP_MAX_ACTIONS||actionBytes>COMPACT_LIMIT)return reject(s,'本册操作存储已到上限；仍可查阅当时账目。');
  reconcileRouteStock(s,patch);
  const daily={...s.daily,...Object.fromEntries(Object.keys(economics).map(k=>[k,at(s.daily[k],0)+economics[k]]))};
  return {ok:true,state:{...s,...patch,daily:patch.daily??daily,revision:s.revision+1,actionBytes,actions:[...s.actions,action]},message};
}
const reject=(s,message)=>({ok:false,state:s,message});
function knownLabel(p){return {clear:'凭证已核清',unverified:'来路未核',missing:'缺少转交证明',disputed:'来路有争议'}[p]??'来路未核';}
const shelfCapacity=s=>STOCK_BASE+(s.unlocked.includes('expansion')?3:0);
const mainStockCount=s=>s.stock.filter(x=>!x.branchId).length;
const displayCapacity=s=>DISPLAY_BASE+(s.unlocked.includes('expansion')?1:0);
const recipeFor=x=>x.workshop??(x.repair?{
  label:'隔班整备成品',parts:2,delta:11,name:x.name+' · 整备件',
  detail:'占用原库位一整班，开下一班时完成；旧来路与耗料记录不变。',
}:null);
const effectiveValue=(lot,item)=>Math.max(1,item.base+(lot.assembled?lot.workshopDelta??0:lot.repaired?item.repair?.delta??0:0));
const recent=(s)=>s.sales.filter(row=>row.day>=s.day-EXPOSURE_DAYS+1);
function demandFor(s,data){
  const shift=shiftOf(data,s.day,s), counts={};
  for(const x of recent(s))counts[x.category]=(counts[x.category]??0)+1;
  const cycles=Math.floor((s.day-1)/data.days.length);
  return Object.fromEntries([...new Set(data.items.map(x=>x.category))].map(k=>{
    const authored=cap(at(shift.demand?.[k],0),-50,65);
    const previous=cap(at(counts[k],0)*4,0,30);
    const jitter=cycles?(rand(s.seed+':demand:'+s.day+':'+k,9)-4):0;
    return [k,cap(authored-previous+jitter+pressureDemand(s,data,shift,k),-55,70)];
  }));
}
function sourceOffers(s,data){
  const day=shiftOf(data,s.day,s);
  return [...routeOffers(s),...pressureOffers(s,data,day),...extraSourceOffers(s,data.network),...(data.returningEnabled?returningOffers(s,data):[])].map(o=>{
    const x=dist(data.items,itemKey(o)), key=dayTag(s.day,o.id), seen=s.inspectedOffers[key]??{clues:[],known:'unverified',discount:0};
    const base=o.ask??Math.max(1,Math.round(x.base*(78+rand(s.seed+':ask:'+key,11))/100));
    const loyalty=cap(rep(s,o.faction)*2,-16,18), before=Math.max(1,Math.round(base*(100-loyalty)/100));
    const ask=Math.max(1,Math.ceil(before*.55),before-seen.discount);
    return {...o,id:key,sourceId:o.id,item:x,seen,price:ask,basePrice:before,
      blocked:rep(s,o.faction)<at(o.requiresRep,-20),bought:s.bought.includes(key)};
  });
}
const TRADE_SIGNS=Object.freeze([
  {id:'repair','name':'维修零件专供',wants:['parts'],buyer:'赏货客·归帆',faction:'guild',budget:196,cost:8,detail:'邀请愿意接零件的买家。公开货架必须有一件来路清楚的零件。'},
  {id:'lights','name':'夜班日用品',wants:['utility','novelty'],buyer:'轮渡采购·柳澄',faction:'locals',budget:150,cost:7,detail:'邀请等着开夜班的旅客。需要展示一件来路核清的日用品或手作。'},
  {id:'archive','name':'档件原貌展',wants:['archive'],buyer:'旧档收藏·夏迅',faction:'outpost',budget:244,cost:11,detail:'邀请只收原貌的档案买主。修整过、来路未核或不在展示位的货不算。'},
]);
function signEligible(s,data,sign){
  return s.stock.some(l=>l.listed&&!l.inWorkshop&&!l.branchId&&l.known==='clear'&&
    !(sign.id==='archive'&&l.repaired)&&sign.wants.includes(dist(data.items,l.itemId)?.category));
}
function clients(s,data){
  const d=shiftOf(data,s.day,s), rows=pressureClients(s,data,d).map(x=>({...x,id:dayTag(s.day,x.id),wants:ls(x.wants)}));
  if(s.unlocked.includes('channel'))rows.push({
    id:dayTag(s.day,'extra-channel'),name:'托收台 · 林迟',faction:'locals',wants:[],budget:180,
    requiresEvidence:'clear',note:'额外托收渠道，只收来路核清的旧物。本日只办一件。',
  });
  const sign=dist(TRADE_SIGNS,s.tradeSign);
  if(sign&&signEligible(s,data,sign))rows.push({id:dayTag(s.day,'sign-'+sign.id),name:sign.buyer,faction:sign.faction,wants:sign.wants,budget:sign.budget,
    preserve:sign.id==='archive',requiresEvidence:'clear',note:'由今天的店招请来，每班只成交一次；照样可以还价。'});
  if(data.returningEnabled)rows.push(...returningBuyers(s,data));
  // An all-category safety net; cannot pay premium, and explicit audit risk still applies.
  rows.push({id:dayTag(s.day,'salvage-desk'),name:'退役物资收纳处',faction:'guild',wants:[],budget:88,
    clearance:true,note:'按退役件低价收一件，不按历史品估价。'});
  return rows.map(x=>({...x,used:s.served.includes(x.id),blocked:rep(s,x.faction)<at(x.requiresRep,-20)}));
}
function ceiling(s,data,row,item,buyer){
  const market=demandFor(s,data)[item.category]??0;
  const p=buyer.clearance?60:112+market+cap(rep(s,buyer.faction)*3,-22,35)+(row.known==='clear'?8:row.known==='disputed'?-18:0);
  const value=effectiveValue(row,item);
  return Math.max(0,Math.min(at(buyer.budget,25000),Math.round(value*p/100)));
}
function canSell(s,data,lot,item,customer){
  if(s.phase!=='open')return '柜台已打烊';
  if(lot.inWorkshop)return '此货正在修理台等隔班整备';
  if(!lot.listed)return '先把这件旧物摆进展示位';
  if(customer.used||customer.blocked)return '客人已成交，或关系尚未达标';
  if((s.attempts[customer.id]??0)>=2)return '客人在这班已问过两次价';
  if(!wants(customer,item))return '客人今天不收这类货';
  if(customer.requiresEvidence&&lot.known!==pstate(customer.requiresEvidence))return '需要核清相应来历';
  if(customer.preserve&&lot.repaired)return '客人只收未修整的原貌';
  if(int(customer.minValue,1,25000)&&effectiveValue(lot,item)<customer.minValue)return '成色未达标';
  return null;
}
const shadePrice=(s,data,x)=>Math.round(x.base*(138+cap(demandFor(s,data)[x.category]??0,-25,35))/100);
const riskPoints=(known,listed)=>({clear:0,unverified:listed?2:1,missing:listed?3:1,disputed:listed?5:2})[known]??1;
function auditStatus(s,data){
  const shift=shiftOf(data,s.day,s), cfg=shift.audit===true?{}:shift.audit;
  const stock=sum(s.stock.map(l=>l.sealed?0:riskPoints(l.known,l.listed)));
  const closed=recent(s).filter(x=>x.channel==='display');
  const exposure=sum(closed.map(x=>x.risk));
  const threshold=cap(at(cfg?.threshold,cfg?.strict?2:5),0,80);
  const risk=cap(stock+exposure+s.riskOffset,0,200);
  return {scheduled:Boolean(cfg),id:cfg?.id??null,title:cfg?.title??'例行来路核对',risk,threshold,stock,exposure,
    adjusted:s.riskOffset,findings:s.stock.filter(l=>!l.sealed&&riskPoints(l.known,l.listed)>0).map(l=>({id:l.id,listed:l.listed,known:l.known})),
    fine:cfg?Math.min(150,Math.max(0,risk-threshold)*(cfg.strict?10:7)):0};
}
function newState(data,seed,signature,errors){return {
  version:SHOP_VERSION,seed,signature,networkSignature:data.network&&!errors.length?hash(networkFingerprint(data.network)).toString(16):null,network:newNetwork(),career:newCareer(),errors,day:1,phase:'open',cash:data.initialCash,parts:data.initialParts,rentPaid:0,
  arrears:0,stock:[],unlocked:[],reputation:Object.fromEntries(FACTIONS.map(k=>[k,0])),daily:baseDaily(data.initialCash),ledger:[],
  jobs:[],jobOutcomes:{},events:{},permits:[],riskOffset:0,sales:[],history:[],bought:[],served:[],attempts:{},
  inspectedOffers:{},workUsed:false,tradeSign:null,heldByAudit:[],workshop:null,workshopFinished:null,result:null,revision:0,actionBytes:0,actions:[],
};}
export function createShop(raw,options={}){
  const data=catalog(raw), errors=validateShopCatalog(raw), seed=safeSeed(options.seed);
  return newState(data,seed,errors.length?'':rulesKey(data),errors);
}
const conditionFor=(s,gate)=>{
  if(!obj(gate))return true;
  if(gate.reputation&&rep(s,gate.reputation.faction)<at(gate.reputation.atLeast,0))return false;
  if(gate.arrears===true&&s.arrears<=0)return false;
  if(gate.arrears===false&&s.arrears>0)return false;
  if(gate.minDay!==undefined&&s.day<gate.minDay)return false;
  return true;
};
function appears(s,data,k,kind){
  const shift=shiftOf(data,s.day,s);
  if(ls(k.days).length&&!k.days.includes(shift.id)&&!k.days.includes(s.day))return false;
  if(int(k.every,1,64)&&((s.day-1-at(k.offset,0))%k.every+k.every)%k.every!==0)return false;
  if(k.requires?.audit===true&&!shift.audit)return false;
  if(k.requires?.audit===false&&shift.audit)return false;
  if(!conditionFor(s,k.requires))return false;
  if(kind==='event'&&ls(shift.events).length&&(!shift.events.includes(k.id)&&!int(k.every,1,64)&&!ls(k.days).length))return false;
  return true;
}
function jobsOn(s,data){
  return data.jobs.filter(j=>appears(s,data,j,'job')&&!s.jobs.some(x=>x.templateId===j.id)&&
    !OWN(s.jobOutcomes,dayTag(s.day,j.id))).map(j=>({...j,id:dayTag(s.day,j.id),templateId:j.id}));
}
function jobFits(s,data,job,lot){
  if(lot.inWorkshop||lot.branchId||lot.sealed||!conditionFor(s,job.requires))return false;
  const req=job.requires??{}, item=dist(data.items,lot.itemId);
  return (!req.category||item.category===req.category)&&(!req.itemId||item.id===req.itemId)&&
    (!req.evidence||lot.known===pstate(req.evidence))&&(!req.repaired||lot.repaired);
}
function eventsOn(s,data){return data.events.filter(k=>appears(s,data,k,'event')&&!OWN(s.events,dayTag(s.day,k.id)))
  .map(k=>({...k,id:dayTag(s.day,k.id),templateId:k.id}));}
function rentOf(s,data){const d=shiftOf(data,s.day,s);return careerRent(s,cap(at(d.rent,36+Math.min(s.day,16)*2),0,500))+networkRent(s,data.network);}
function canUnlock(s,u){return s.phase==='open'&&!s.unlocked.includes(u.id)&&s.day>=at(u.day,1)&&s.cash>=at(u.cost,0);}
function safeClaim(lot,evidence){return knownFrom(lot.known,evidence);}
// A standing shipping rule is lower priority than commitments accepted by hand.
function staffProtection(s,data,day,stock){
  const opening={...s,day,phase:'open',stock};
  const liveJobs=s.jobs.filter(j=>j.due>=day).map(j=>dist(data.jobs,j.templateId)).filter(Boolean);
  const bookings=data.returningEnabled?returningBuyers(opening,data).filter(x=>x.returningPlan):[];
  const claim=(day===s.day?s.pressure:nextPressure(s,data,day,stock).pressure)?.claimTarget;
  return lot=>(claim?.day===day&&claim.id===lot.id)||liveJobs.some(j=>jobFits(opening,data,j,lot))||
    bookings.some(x=>ls(x.wants).includes(lot.itemId));
}
const SALE_ACTIONS=new Set(['inspect_offer','buy','stock_inspect','display','unlist','repair','hold','dispose','sell','pay_arrears',
  'unlock','accept_job','fulfill_job','choose_event','close_day','next_day','side_work','start_work',...Object.keys(NETWORK_KEYS),...Object.keys(CAREER_KEYS),...Object.keys(SHELF_KEYS),...Object.keys(RETURNING_KEYS),...Object.keys(SEQUEL_KEYS),...Object.keys(ROUTE_KEYS),...Object.keys(PRESSURE_KEYS),'trade_sign','trade_seal','trade_release','trade_shade','trade_mislabel','trade_claim']);
const requiredKeys={inspect_offer:['id','clueId'],buy:['id','quoteRev'],stock_inspect:['id','clueId'],
  display:['id','price'],unlist:['id'],repair:['id'],hold:['id'],dispose:['id'],sell:['id','customerId','ask','quoteRev'],
  pay_arrears:['amount'],unlock:['id'],accept_job:['id'],fulfill_job:['id','stockId'],choose_event:['id','choiceId'],
  close_day:[],next_day:[],side_work:[],start_work:['id'],...NETWORK_KEYS,...CAREER_KEYS,...SHELF_KEYS,...RETURNING_KEYS,...SEQUEL_KEYS,...ROUTE_KEYS,...PRESSURE_KEYS,trade_sign:['id'],trade_seal:['id'],trade_release:['id'],trade_shade:['id','quoteRev'],trade_mislabel:['id','quoteRev'],trade_claim:['id']};
function compactAction(x){
  if(!obj(x)||!SALE_ACTIONS.has(x.type))return null;
  const base=requiredKeys[x.type];
  const keys=x.type==='buy'&&OWN(x,'price')?[...base,'price']:base;
  if(Object.keys(x).some(k=>k!=='type'&&!keys.includes(k))||keys.some(k=>!OWN(x,k)))return null;
  for(const k of keys)
    if(k==='x'||k==='y'?!int(x[k],0,k==='x'?5:2):k==='rotated'?typeof x[k]!=='boolean':k==='lotIds'?!(Array.isArray(x[k])&&x[k].length>=1&&x[k].length<=3&&new Set(x[k]).size===x[k].length&&x[k].every(id)):k==='quoteRev'?!int(x[k],0,SHOP_MAX_ACTIONS):['price','ask','amount'].includes(k)?!int(x[k],1,CASH_MAX):!id(x[k]))return null;
  return [x.type,...keys.map(k=>k==='lotIds'?[...x[k]]:x[k])];
}
function expandAction(a){
  if(!Array.isArray(a)||!SALE_ACTIONS.has(a[0]))return null;
  const keys=a[0]==='buy'&&a.length===4?[...requiredKeys.buy,'price']:requiredKeys[a[0]];
  if(a.length!==1+keys.length)return null;
  return {type:a[0],...Object.fromEntries(keys.map((k,i)=>[k,a[i+1]]))};
}
function effect(s,e){
  const x=e??{}, faction=x.faction;
  const cash=cap(at(x.cash,0),-5000,5000), parts=cap(at(x.parts,0),-8,8);
  const next={cash:cap(s.cash+cash,0,CASH_MAX),parts:cap(s.parts+parts,0,20),reputation:boundedRep(s,faction,cap(at(x.standing,0),-10,10)),
    riskOffset:cap(s.riskOffset+cap(at(x.auditRisk,0),-10,10),-10,20),permits:s.permits,unlocked:s.unlocked};
  if(id(x.permit)&&!s.permits.includes(x.permit)){
    next.permits=[...s.permits,x.permit];
    if(DEFAULT_UNLOCKS.some(u=>u.id===x.permit)&&!s.unlocked.includes(x.permit))next.unlocked=[...s.unlocked,x.permit];
  }
  return next;
}
function line(e){return str(e)?e:'';}
function closeDay(s,data,act){
  const inspection=auditStatus(s,data), scheduled=inspection.scheduled;
  const rent=rentOf(s,data), fine=inspection.fine, due=rent+fine;
  const expiry=s.jobs.filter(j=>j.due<=s.day);
  let patch={...s};
  const expired=[];
  for(const j of expiry){
    const d=dist(data.jobs,j.templateId);
    if(d?.expired)patch={...patch,...effect(patch,d.expired)};
    expired.push(j.id);
  }
  // Only the explicitly opted-in career can see detention, and only with a scheduled
  // over-limit inspection and an actually displayed, disputed lot; old saves never gain this rule implicitly.
  const detained=scheduled&&Boolean(s.career?.enrolled)&&fine>0?s.stock.filter(l=>l.known==='disputed'&&l.listed&&!l.sealed).slice(0,1):[];
  if(detained.length){
    patch={...patch,stock:s.stock.filter(l=>!detained.includes(l)),
      heldByAudit:[...s.heldByAudit,...detained.map(l=>({...l,listed:false,price:0,detainedDay:s.day}))]};
  }
  const paidAfter=Math.min(patch.cash,due), debtAfter=s.arrears+due-paidAfter;
  const result={day:s.day,title:'第 '+s.day+' 班日结',revenue:s.daily.revenue,expenses:s.daily.expenses,rent,
    paid:paidAfter,newArrears:due-paidAfter,arrears:debtAfter,inspection:scheduled?inspection:null,
    openingCash:s.daily.openingCash,closingCash:patch.cash-paidAfter,...(detained.length?{seized:detained.map(l=>dist(data.items,l.itemId)?.name??'争议货')}:{}),trades:s.daily.trades,purchases:s.daily.purchases,
    repairs:s.daily.repairs,net:s.daily.revenue-s.daily.expenses-due,expired,stockCount:patch.stock.length};
  return track(s,data,act,'当班已结：租金 '+money(rent)+(fine?'，来路核对费用 '+money(fine):'')+
    (due-paidAfter?'，未付部分记入欠款。':'。')+(detained.length?' 有一件展示架争议货暂扣，后续可在账簿办理。':''),{
    ...patch,...closePressure(s,data,shiftOf(data,s.day,s)),phase:'settlement',cash:patch.cash-paidAfter,arrears:debtAfter,rentPaid:s.rentPaid+Math.min(rent,paidAfter),
    result,jobs:s.jobs.filter(j=>j.due>s.day),ledger:[...s.ledger,result].slice(-LEDGER_LIMIT),
    jobOutcomes:{...s.jobOutcomes,...Object.fromEntries(expired.map(key=>[key,'expired']))},
  });
}

export function applyShopAction(state,raw,action){
  const act=compactAction(action);
  if(!act||!state||state.errors?.length)return reject(state,'账本或选项无效');
  const data=catalog(raw), s=state;
  const type=action.type;
  if(type==='next_day'){
    if(s.phase!=='settlement'||s.day>=SHOP_MAX_DAYS)return reject(s,'先结完本班账；账册最后一页只读。');
    const day=s.day+1;
    const work=s.workshop&&s.workshop.due<=day&&s.workshop, source=work&&dist(s.stock,work.stockId);
    const product=source&&dist(data.items,work.outputItemId);
    const ready=source&&product?{
      stockId:source.id,itemId:product.id,name:work.name,day,parts:work.parts,
    }:null;
    const stock=ready?s.stock.map(x=>x===source?{
      ...x,itemId:product.id,originItemId:x.itemId,customName:work.name,inWorkshop:false,assembled:true,
      ...(product.id!==x.itemId?{originalClues:x.clues,clues:[]}:{}),
      repaired:true,workshopDelta:work.delta,finishedDay:day,
    }:x):s.stock;
    const ext=afterNetworkDay(s,data.items,day,stock,data.network,eligibleStock=>staffProtection(s,data,day,eligibleStock));
    const route=nextRoute(s,ext.stock,day);
    const message='第 '+day+' 班开门。昨天未处理的旧物仍在架上。'+(ready?' 整备完成：「'+ready.name+'」，可重新挂牌或交付。':'')+(ext.network.finished?' 工坊完工：「'+ext.network.finished.name+'」。':'');
    return track(s,data,act,message,{
      day,phase:'open',tradeSign:null,daily:baseDaily(s.cash),result:null,workUsed:false,inspectedOffers:{},bought:[],served:[],attempts:{},
      ...ext,...route,...nextPressure(s,data,day,route.stock),career:nextCareer(s,day),workshop:ready?null:s.workshop,workshopFinished:ready,
      riskOffset:s.riskOffset>0?s.riskOffset-1:s.riskOffset<0?s.riskOffset+1:0,
      sales:recent(s).filter(x=>x.day>=day-EXPOSURE_DAYS+1),
    });
  }
  if(OWN(SEQUEL_KEYS,type))return data.sequelEnabled?applySequel({state:s,data,action,act,track,reject}):reject(s,'这一版账簿未开放续章。');
  if(type==='pay_arrears'){
    if(action.amount>s.cash||action.amount>s.arrears)return reject(s,'支付额不能超过现银或欠租');
    return track(s,data,act,'已偿还 '+money(action.amount)+' 欠款，不影响库存。',{
      cash:s.cash-action.amount,arrears:s.arrears-action.amount,
    });
  }
  if(s.phase!=='open')return reject(s,'本班已结算，只能翻页、查看或偿还欠款');
  if(type==='close_day')return closeDay(s,data,act);
  if(OWN(PRESSURE_KEYS,type))return data.pressureEnabled?applyPressure({state:s,data,base:shiftOf(data,s.day,s),action,act,track,reject}):reject(s,'这版账簿尚不支持港区变局。');
  if(OWN(ROUTE_KEYS,type))return data.routesEnabled?applyRoute({state:s,data,action,act,track,reject}):reject(s,'这版账簿尚不支持经营路线。');
  if(OWN(SHELF_KEYS,type))return data.shelfEnabled?applyShelf({
    state:s,data,action,act,track,reject,displayCapacity:displayCapacity(s),
    estimate:lot=>{const x=dist(data.items,lot.itemId);return Math.min(Math.max(45,x.base*4),Math.max(1,Math.round(effectiveValue(lot,x)*(108+demandFor(s,data)[x.category])/100)));},
  }):reject(s,'这版账簿不支持陈列位置。');
  if(OWN(RETURNING_KEYS,type))return data.returningEnabled?applyReturning({state:s,data,action,act,track,reject}):reject(s,'这版账簿未开放回访。');
  if(type==='trade_claim'){
    const lot=dist(s.heldByAudit,action.id);
    if(!data.careerEnabled||!s.career?.enrolled||!lot||s.day<=lot.detainedDay||s.cash<12||mainStockCount(s)>=shelfCapacity(s))return reject(s,'下一班起可办理暂扣货；需要库位和 12 银保管费。');
    return track(s,data,act,'已领回暂扣货，未改变来路争议。',{cash:s.cash-12,stock:[...s.stock,{...lot,detainedDay:null}],
      heldByAudit:s.heldByAudit.filter(x=>x!==lot)},{expenses:12});
  }
  if(['trade_seal','trade_release','trade_shade','trade_mislabel'].includes(type)){
    const lot=dist(s.stock,action.id), item=lot&&dist(data.items,lot.itemId);
    if(!data.careerEnabled||!s.career?.enrolled||!lot||!item||lot.branchId||lot.inWorkshop)return reject(s,'该货不可在此处置。');
    const change=(v)=>s.stock.map(x=>x===lot?{...x,...v}:x);
    if(type==='trade_seal'){
      if(lot.sealed||lot.known==='clear'||lot.listed||s.stock.some(x=>x.sealed)||s.cash<5)return reject(s,'只封存一件已撤展、来路未核的库存，封签费 5 银。');
      return track(s,data,act,'物件封存。仍占原库位，不能出货或进工坊，复核取出后再处理。',{cash:s.cash-5,stock:change({sealed:s.day})},{expenses:5});
    }
    if(type==='trade_release'){
      if(!lot.sealed||lot.sealed===s.day)return reject(s,'封存后至少要到下一班才能拆签。');
      return track(s,data,act,'已拆签，物件回到主店后架。',{stock:change({sealed:null})});
    }
    if(type==='trade_mislabel'){
      if(s.day<8||!s.career.licenses.includes('guild')||item.category!=='archive'||lot.known!=='clear'||!lot.repaired||lot.sealed||lot.listed||s.served.includes('late-window')||action.quoteRev!==s.revision)
        return reject(s,'只在第 8 班起向暗窗出售主店后架、核清并整备过的档件；需要商会循环标与本班报价。');
      const amount=Math.round(item.base*1.72);
      return track(s,data,act,'已将整备档件按「原样」交给匿名委托。实收 '+money(amount)+'；留有误标记录，审查会计入 16 点风险。',{
        cash:cap(s.cash+amount,0,CASH_MAX),stock:s.stock.filter(x=>x!==lot),served:[...s.served,'late-window'],
        reputation:boundedRep(s,'outpost',-3),sales:[...recent(s),{day:s.day,category:item.category,risk:16,channel:'display',stockId:lot.id}],
        history:[...s.history,{day:s.day,itemId:item.id,stockId:lot.id,outcome:'mislabelled',amount}].slice(-144),
      },{revenue:amount,trades:1});
    }
    if(s.day<6||!s.career.licenses.includes('guild')||lot.sealed||lot.listed||s.served.includes('late-window')||!['missing','disputed'].includes(lot.known)){
      return reject(s,'须第 6 班起持商会循环标；只收后架有明确争议或缺签的货，每班一件。');
    }
    if(action.quoteRev!==s.revision)return reject(s,'这份报价已变，请刷新货单。');
    const amount=shadePrice(s,data,item);
    return track(s,data,act,'暗窗已收走「'+item.name+'」，今班入账 '+money(amount)+'；未来四班仍在核查记录，出库不等于消除来路。',{
      cash:cap(s.cash+amount,0,CASH_MAX),stock:s.stock.filter(x=>x!==lot),served:[...s.served,'late-window'],
      reputation:boundedRep(s,'outpost',-2),sales:[...recent(s),{day:s.day,category:item.category,risk:lot.known==='disputed'?12:8,channel:'display',stockId:lot.id}],
      history:[...s.history,{day:s.day,stockId:lot.id,itemId:item.id,outcome:'sold',amount}].slice(-144),
    },{revenue:amount,trades:1});
  }
  if(type==='trade_sign'){
    const sign=dist(TRADE_SIGNS,action.id);
    if(!data.careerEnabled||!sign||s.tradeSign||s.cash<sign.cost||!signEligible(s,data,sign))return reject(s,'须先摆出合适的核清货，每班只挂一次且费用须付清。');
    return track(s,data,act,'已挂「'+sign.name+'」。'+sign.buyer+'来了，可在货架向这位顾客报价。',{tradeSign:sign.id,cash:s.cash-sign.cost},{expenses:sign.cost});
  }

  if(OWN(CAREER_KEYS,type))return data.careerEnabled?applyCareer({state:s,data,action,act,track,reject,maxDay:SHOP_MAX_DAYS}):reject(s,'这版账簿不支持事业功能');
  if(OWN(NETWORK_KEYS,type))return applyNetwork({state:s,data,action,act,track,reject,demand:demandFor(s,data),maxDay:SHOP_MAX_DAYS,mainFull:mainStockCount(s)>=shelfCapacity(s),
    economics:(l,amount)=>{const item=dist(data.items,l.itemId);return {cash:cap(s.cash+amount,0,CASH_MAX),
      sales:[...recent(s),{day:s.day,category:item.category,risk:0,channel:'branch',stockId:l.id}],
      history:[...s.history,{day:s.day,itemId:item.id,stockId:l.id,outcome:'sold',amount}].slice(-144)};},
  });

  if(type==='side_work'){
    if(s.workUsed||s.cash>=85)return reject(s,'本班周转小工已做过，或现金仍够周转');
    return track(s,data,act,'提早帮公用柜抄完收条，结得 '+money(92)+' 和一枚修理件。',{
      cash:cap(s.cash+92,0,CASH_MAX),parts:cap(s.parts+1,0,20),workUsed:true,
    },{revenue:92,work:1});
  }
  if(type==='inspect_offer'||type==='buy'){
    const o=sourceOffers(s,data).find(x=>x.id===action.id);
    if(!o||o.bought||o.blocked)return reject(s,'此供货单不在当班，或客人已走');
    if(type==='inspect_offer'){
      const clue=ls(o.item.clues).find(q=>q.id===action.clueId);
      if(!clue||o.seen.clues.includes(action.clueId)||o.seen.clues.length>=2)return reject(s,'这条供货线索已看或鉴定两处已用完');
      const read={clues:[...o.seen.clues,clue.id],known:knownFrom(o.seen.known,clue.evidence),
        discount:o.seen.discount+cap(at(clue.discount,0),0,2000)};
      return track(s,data,act,clue.detail,{inspectedOffers:{...s.inspectedOffers,[o.id]:read}});
    }
    if(action.quoteRev!==s.revision||(action.price!==undefined&&action.price!==o.price))return reject(s,'这是旧的收货报价，请刷新商单');
    if(mainStockCount(s)>=shelfCapacity(s)||s.cash<o.price)return reject(s,'库位或营运银不足，当前收不下');
    const lot={id:'lot-'+o.id,itemId:o.item.id,acquired:s.day,paid:o.price,known:o.seen.known,clues:[...o.seen.clues],
      listed:false,price:0,repaired:false,supplier:o.supplier??'寄货柜',faction:o.faction??null};
    return track(s,data,act,'已收下「'+o.item.name+'」，支出 '+money(o.price)+'。未自动上架。',{
      cash:s.cash-o.price,stock:[...s.stock,lot],bought:[...s.bought,o.id],
      reputation:boundedRep(s,o.faction,1),
      history:[...s.history,{day:s.day,itemId:o.item.id,stockId:lot.id,outcome:'bought',amount:o.price}].slice(-144),
    },{expenses:o.price,purchases:1});
  }
  if(type==='unlock'){
    const u=dist(data.unlocks,action.id);
    if(!u||!canUnlock(s,u))return reject(s,'该设施还没到开放日，或营运银不足');
    const cost=cap(at(u.cost,0),0,5000);
    return track(s,data,act,'本店开放「'+u.label+'」。',{cash:s.cash-cost,unlocked:[...s.unlocked,u.id]},
      {expenses:cost});
  }
  if(type==='choose_event'){
    const ev=eventsOn(s,data).find(x=>x.id===action.id), choice=ev&&dist(ev.choices,action.choiceId);
    if(!choice||!conditionFor(s,choice.requires))return reject(s,'该事件选项已处理或今天不可用');
    const led=choice.effect??{};
    const cash=cap(at(led.cash,0),-5000,5000), parts=cap(at(led.parts,0),-8,8);
    if(s.cash+cash<0||s.parts+parts<0)return reject(s,'事件所需的营运银或零件不足');
    const patch={...effect(s,led),events:{...s.events,[ev.id]:choice.id}};
    return track(s,data,act,choice.detail??choice.label,patch,{revenue:Math.max(0,cash),expenses:Math.max(0,-cash)});
  }
  if(type==='accept_job'){
    const j=jobsOn(s,data).find(x=>x.id===action.id);
    if(!j||s.jobs.length>=5)return reject(s,'该委托已接，或本日最多可同时挂五单');
    const due=s.day+cap(at(j.duration,1),1,8)-1;
    return track(s,data,act,'已接「'+j.title+'」。可在第 '+due+' 班结算前交付。',{
      jobs:[...s.jobs,{id:j.id,templateId:j.templateId,accepted:s.day,due}],
    });
  }

  const lot=dist(s.stock,type==='fulfill_job'?action.stockId:action.id);
  const item=lot&&dist(data.items,lot.itemId);
  if(!lot||!item)return reject(s,'此物件不在你的库存中');
  const replace=(change)=>s.stock.map(x=>x===lot?{...lot,...change}:x);
  const remove=()=>s.stock.filter(x=>x!==lot);
  const journal=(outcome,amount)=>[...s.history,{day:s.day,itemId:item.id,stockId:lot.id,outcome,amount}].slice(-144);
  if(lot.sealed)return reject(s,'请先到下一班拆签，再在主店操作这件货。');
  if(lot.branchId)return reject(s,'这件货在分店，先调回主店再操作。');
  if(lot.inWorkshop)return reject(s,'此货在修理台占位，无需等待现实时间，开下一班会交库');
  if(type==='start_work'){
    const recipe=recipeFor(item), output=recipe&&dist(data.items,recipe.outputItemId??item.id);
    if(!recipe||!output||!s.unlocked.includes('workbench')||s.workshop||s.network?.queue||lot.assembled||s.parts<recipe.parts||s.day>=SHOP_MAX_DAYS)
      return reject(s,'没有可用的隔班工位、备件不足、已整备或当册没有下一班');
    const name=recipe.name??(recipe.outputItemId?output.name:item.name+' · 整备件');
    return track(s,data,act,'已耗用 '+recipe.parts+' 枚修理件，「'+name+'」下班开柜后交回原库位。',{
      parts:s.parts-recipe.parts,stock:replace({listed:false,price:0,inWorkshop:true,held:true}),
      workshop:{stockId:lot.id,outputItemId:output.id,due:s.day+1,parts:recipe.parts,delta:recipe.delta,name},
    },{repairs:1});
  }
  if(type==='stock_inspect'){
    const clue=ls(item.clues).find(q=>q.id===action.clueId);
    if(!clue||lot.clues.includes(clue.id)||lot.clues.length>=4)return reject(s,'无未读的这条库存证据');
    const known=safeClaim(lot,clue.evidence);
    return track(s,data,act,clue.detail+' · '+knownLabel(known),{stock:replace({known,clues:[...lot.clues,clue.id]})});
  }
  if(type==='display'){
    if(!lot.listed&&s.stock.filter(x=>x.listed).length>=displayCapacity(s))return reject(s,'展示格满了，先撤下一件');
    if(data.shelfEnabled&&!lot.listed&&s.stock.some(l=>l.listed&&l.shelfPosition)&&!shelfFirstFor(shelfView(s,data),lot.id))return reject(s,'这件物品放不下。先挪动陈列、旋转货物，或点整理货架。');
    if(action.price>Math.max(45,item.base*4))return reject(s,'标价不能超出这件旧物的合理范围');
    return track(s,data,act,'「'+item.name+'」已上架，标价 '+money(action.price)+'。',{
      stock:replace({listed:true,price:action.price,...(!lot.listed&&data.shelfEnabled?{shelfPosition:null}:{})}),
    });
  }
  if(type==='hold'||type==='unlist'){
    if(type==='unlist'&&!lot.listed)return reject(s,'这件货没有在展示');
    if(type==='hold'&&!lot.listed&&lot.held===true)return reject(s,'这件旧物已保留在后架');
    return track(s,data,act,'已移至后架；物件与来路记录都保留。',{
      stock:replace({listed:false,price:0,held:true}),history:journal('held',0),
    });
  }
  if(type==='repair'){
    if(!s.unlocked.includes('workbench')||lot.repaired||!item.repair||s.parts<item.repair.parts)
      return reject(s,'尚未开放修理、已经修过，或修理件不够');
    const detail=line(item.repair.detail)||'修整已记在货签。';
    return track(s,data,act,detail,{
      parts:s.parts-item.repair.parts,stock:replace({repaired:true}),
    },{repairs:1});
  }
  if(type==='dispose'){
    return track(s,data,act,'已将「'+item.name+'」送作退役拆件，不回收银。',{
      stock:remove(),parts:cap(s.parts+cap(at(item.salvageParts,1),0,4),0,20),history:journal('disposed',0),
    });
  }
  if(type==='sell'){
    if(action.quoteRev!==s.revision)return reject(s,'此顾客的报价已更新，请重看');
    const buyer=clients(s,data).find(x=>x.id===action.customerId);
    if(!buyer)return reject(s,'这位客人不是本班持单人');
    const gated=canSell(s,data,lot,item,buyer);
    if(gated)return reject(s,gated);
    if(action.ask>Math.max(lot.price,item.base*4))return reject(s,'临柜报价超出这件旧物可填范围');
    const accepted=action.ask<=ceiling(s,data,lot,item,buyer);
    if(!accepted){
      return track(s,data,act,buyer.name+' 没有接这口价。旧物仍在；本班同一顾客最多试两次。',{
        attempts:{...s.attempts,[buyer.id]:(s.attempts[buyer.id]??0)+1},
      });
    }
    const risk=riskPoints(lot.known,true);
    return track(s,data,act,'「'+item.name+'」售给 '+buyer.name+'，收入 '+money(action.ask)+'。',{
      cash:cap(s.cash+action.ask,0,CASH_MAX),stock:remove(),served:[...s.served,buyer.id],
      reputation:boundedRep(s,buyer.faction,lot.known==='disputed'?-2:lot.known==='clear'?2:1),
      sales:[...recent(s),{day:s.day,category:item.category,risk,channel:'display',stockId:lot.id}],
      history:journal('sold',action.ask),
      ...(data.returningEnabled?recordReturningSale(s,{buyer,lot,item,amount:action.ask}):{}),
      ...(data.sequelEnabled?rememberSequelSale(s,{buyer,item,amount:action.ask}):{}),
    },{revenue:action.ask,trades:1});
  }
  if(type==='fulfill_job'){
    const active=dist(s.jobs,action.id), j=active&&dist(data.jobs,active.templateId);
    if(!j||s.day>active.due||!jobFits(s,data,j,lot))return reject(s,'委托未接受、已到期或这件货不符合');
    const pay=cap(at(j.reward?.cash,0),0,5000);
    const patch=effect(s,{...j.reward,cash:pay});
    return track(s,data,act,j.ending??'委托已交货并结账。',{
      ...patch,stock:remove(),jobs:s.jobs.filter(x=>x!==active),jobOutcomes:{...s.jobOutcomes,[active.id]:'fulfilled'},
      sales:[...recent(s),{day:s.day,category:item.category,risk:0,channel:'commission',stockId:lot.id}],
      history:journal('sold',pay),
    },{revenue:pay,trades:1});
  }
  return reject(s,'当前没有这项柜台操作');
}

const option=(type,label,more={})=>({type,label,disabled:false,...more});
function clueView(item,taken,max){
  return ls(item.clues).map(q=>({id:q.id,label:q.label,visible:taken.includes(q.id),
    disabled:taken.includes(q.id)||taken.length>=max,detail:taken.includes(q.id)?q.detail:null}));
}
function followup(s,data){
  const rules=ls(shiftOf(data,s.day,s).followup);
  return rules.filter(r=>{
    const gate=r.if??{};
    if(gate.faction)return rep(s,gate.faction)>=at(gate.atLeast,0);
    if(gate.itemId)return s.history.some(x=>x.itemId===gate.itemId&&x.outcome===gate.outcome);
    return false;
  }).map(r=>r.text);
}
export function getShopView(s,raw){
  const data=catalog(raw), live=s.phase==='open', shift=shiftOf(data,s.day,s), buyers=clients(s,data), demand=demandFor(s,data),
    audit=auditStatus(s,data), displayed=s.stock.filter(x=>x.listed).length;
  // Never reveal provisional evidence text or authored truth before selecting an inspection.
  const offers=sourceOffers(s,data).map(o=>{
    const x=o.item, clues=clueView(x,o.seen.clues,2), reason=!live?'柜台已打烊':o.bought?'已收货':o.blocked?'供货关系未达':
      mainStockCount(s)>=shelfCapacity(s)?'货架已满':s.cash<o.price?'营运银不足':null;
    return {
      id:o.id,sourceId:o.sourceId,itemId:x.id,name:x.name,category:x.category,art:x.art,description:x.description,
      provenance:o.seen.known,provenanceLabel:knownLabel(o.seen.known),condition:x.condition,
      supplier:o.supplier??'夜班货摊',stopName:o.stopName??null,faction:o.faction??null,price:o.price,marketValue:Math.max(1,Math.round(x.base*(100+demand[x.category])/100)),
      basePrice:o.basePrice,clues,bought:o.bought,options:[
        ...clues.map(q=>option('inspect_offer',q.label,{id:o.id,clueId:q.id,disabled:!live||o.bought||o.blocked||q.disabled,detail:q.detail,
          reason:q.visible?'已查过':q.disabled?'供货单最多查两处':o.blocked?'供货关系未达':null})),
        option('buy','收下', {id:o.id,quoteRev:s.revision,price:o.price,cost:o.price,disabled:Boolean(reason),reason}),
      ],
    };
  });
  const stock=s.stock.map(lot=>{
    const x=dist(data.items,lot.itemId), clues=clueView(x,lot.clues,4);
    const estimate=Math.max(1,Math.round(effectiveValue(lot,x)*(108+demand[x.category])/100));
    const options=clues.map(q=>option('stock_inspect',q.label,{id:lot.id,clueId:q.id,disabled:!live||q.disabled,
      detail:q.detail,reason:q.visible?'已查过':q.disabled?'已查到柜台允许的上限':null}));
    options.push(option('display',lot.listed?'改展示价':'放进展示格',{id:lot.id,price:lot.listed?lot.price:estimate,
      min:1,max:Math.max(45,x.base*4),disabled:!live||(!lot.listed&&displayed>=displayCapacity(s)),reason:!lot.listed&&displayed>=displayCapacity(s)?'展示格已满':null}));
    if(lot.listed)options.push(option('unlist','撤回后架',{id:lot.id,disabled:!live}));
    if(x.repair)options.push(option('repair',x.repair.label??'修整旧物',{
      id:lot.id,disabled:!live||!s.unlocked.includes('workbench')||lot.repaired||s.parts<x.repair.parts,
      costParts:x.repair.parts,delta:x.repair.delta,detail:x.repair.detail??null,
      reason:lot.repaired?'已经修整':!s.unlocked.includes('workbench')?'修理台未开放':s.parts<x.repair.parts?'修理件不足':null,
    }));
    options.push(option('dispose','送作拆件',{id:lot.id,disabled:!live,detail:'不回收营运银。'}));
    const recipe=recipeFor(x);
    if(recipe&&!lot.assembled)options.push(option('start_work',recipe.label??'隔班整备成品',{
      id:lot.id,costParts:recipe.parts,delta:recipe.delta,detail:recipe.detail??null,
      disabled:!live||!s.unlocked.includes('workbench')||Boolean(s.workshop||s.network?.queue)||s.parts<recipe.parts||s.day>=SHOP_MAX_DAYS,
      reason:!s.unlocked.includes('workbench')?'修理台未开放':(s.workshop||s.network?.queue)?'已有整备件占着工位':s.parts<recipe.parts?'修理件不足':s.day>=SHOP_MAX_DAYS?'本册没有下一班':null,
    }));
    const quotes=[];
    if(lot.listed)for(const b of buyers){
      const reason=canSell(s,data,lot,x,b);
      const amount=ceiling(s,data,lot,x,b);
      const quote=option('sell','向 '+b.name+' 提价',{
        id:lot.id,customerId:b.id,quoteRev:s.revision,ask:lot.price,min:1,max:Math.max(lot.price,x.base*4),willing:amount,
        disabled:Boolean(reason),reason,detail:!reason?(lot.price>amount?'当前标价超出客人接受范围，可以降价再谈。':b.note??null):b.note??null,
      });
      quotes.push(quote);
    }
    for(const j of s.jobs){
      const model=dist(data.jobs,j.templateId);
      if(model&&jobFits(s,data,model,lot))options.push(option('fulfill_job','交付「'+model.title+'」',{
        id:j.id,stockId:lot.id,disabled:!live,proceeds:at(model.reward?.cash,0),
      }));
    }
    let custody=[];
    if(data.careerEnabled&&s.career?.enrolled&&!lot.branchId&&!lot.inWorkshop){
      if(lot.sealed)custody=[option('trade_release','拆下封签',{id:lot.id,disabled:!live||lot.sealed===s.day,reason:lot.sealed===s.day?'下一班才可拆签':null})];
      else if(lot.known!=='clear'&&!lot.listed){
        custody.push(option('trade_seal','放进封签保管位',{id:lot.id,cost:5,disabled:!live||s.cash<5||s.stock.some(x=>x.sealed),detail:'至少封存一班。占原库位，本班不列作展示或交易风险。'}));
        if(['missing','disputed'].includes(lot.known)&&s.day>=6&&s.career.licenses.includes('guild'))custody.push(option('trade_shade','向暗窗出货 · '+shadePrice(s,data,x)+' 银',{
          id:lot.id,quoteRev:s.revision,proceeds:shadePrice(s,data,x),disabled:!live||s.served.includes('late-window'),detail:'报价 '+shadePrice(s,data,x)+' 银；接下来四班仍有较高复核风险，口岸声望下降。',
        }));
      }
    }
    if(data.careerEnabled&&s.career?.enrolled&&s.career.licenses.includes('guild')&&s.day>=8&&!lot.sealed&&!lot.listed&&!lot.branchId&&!lot.inWorkshop&&x.category==='archive'&&lot.known==='clear'&&lot.repaired){
      const amount=Math.round(x.base*1.72);
      custody.push(option('trade_mislabel','把整备档件错标为原貌 · '+amount+' 银',{
        id:lot.id,quoteRev:s.revision,disabled:!live||s.served.includes('late-window'),detail:'会损失口岸关系并留下 16 点复核风险。也可以按整备品正常出售。',
      }));
    }
    return {...lot,name:lot.customName??x.name,art:x.art,category:x.category,description:x.description,condition:lot.sealed?'封存待核':lot.inWorkshop?'隔班整备中':lot.branchId?'分店库位 · '+(data.network?.branches?.find(b=>b.id===lot.branchId)?.name??'在途'):x.condition,
      provenance:lot.known,provenanceLabel:knownLabel(lot.known),clues,estimate,options:lot.inWorkshop||lot.branchId?[]:lot.sealed?custody:[...options,...custody,...quotes],quotes:lot.branchId?[]:quotes};
  });
  const jobs=[
    ...s.jobs.map(j=>{
      const x=dist(data.jobs,j.templateId);
      const options=s.stock.filter(l=>x&&jobFits(s,data,x,l)).map(l=>option('fulfill_job','交出 '+dist(data.items,l.itemId).name,{
        id:j.id,stockId:l.id,disabled:!live,proceeds:at(x.reward?.cash,0),
      }));
      return {...j,title:x?.title,brief:x?.brief,reward:x?.reward,requirements:x?.requires,options,active:true};
    }),
    ...jobsOn(s,data).filter(j=>live).slice(0,3).map(j=>({id:j.id,title:j.title,brief:j.brief,reward:j.reward,
      requirements:j.requires,duration:j.duration,options:[option('accept_job','接委托',{id:j.id,disabled:s.jobs.length>=5})]})),
  ];
  const events=live?eventsOn(s,data).slice(0,2).map(e=>({id:e.id,title:e.title,brief:e.brief,options:ls(e.choices).map(c=>{
    const blocked=!conditionFor(s,c.requires)||s.cash+at(c.effect?.cash,0)<0||s.parts+at(c.effect?.parts,0)<0;
    return option('choose_event',c.label,{id:e.id,choiceId:c.id,disabled:blocked,reason:blocked?'所需营运银、零件或声望不足':null,detail:c.detail});
  })})):[];
  const unlocks=data.unlocks.map(u=>({...u,unlocked:s.unlocked.includes(u.id),options:s.unlocked.includes(u.id)?[]:[
    option('unlock',u.label,{id:u.id,disabled:!canUnlock(s,u),cost:u.cost,reason:s.day<at(u.day,1)?'第 '+u.day+' 班后开放':s.cash<at(u.cost,0)?'营运银不足':null}),
  ]}));
  const options=live?[option('close_day','结束此班并结账')]:
    s.day<SHOP_MAX_DAYS?[option('next_day','开下一班')]:[];
  if(s.arrears>0&&s.cash>0)options.push(option('pay_arrears','偿还欠款',{amount:Math.min(s.arrears,s.cash),max:Math.min(s.arrears,s.cash)}));
  if(live&&s.cash<85&&!s.workUsed)options.push(option('side_work','做一件周转小工',{detail:'本班一次，不花库存也不花现实时间。'}));
  const signs=data.careerEnabled?TRADE_SIGNS.map(sign=>{
    const reason=!live?'本班已打烊':s.tradeSign?(s.tradeSign===sign.id?'本班已挂牌':'本班只能选一种店招'):s.cash<sign.cost?'营运银不足':!signEligible(s,data,sign)?'先在货架摆出相符的核清货':null;
    return {...sign,active:s.tradeSign===sign.id,options:[option('trade_sign','挂店招',{id:sign.id,cost:sign.cost,reason,disabled:!!reason})]};
  }):[];
  const status=!live?'settlement':s.arrears>0?'overdue':audit.scheduled?'inspecting':'ready';
  const movementNames={bought:'收入旧物',sold:'办理出货',held:'移到后架',disposed:'送去拆件',mislabelled:'暗窗误标出货',reported:'递交核查',returned:'交还保管'};
  const movements=s.history.map(x=>({...x,type:x.outcome,label:(movementNames[x.outcome]??'柜台往来')+' · '+
    (dist(data.items,x.itemId)?.name??'旧物')}));
  const ledger=[...movements,...s.ledger].sort((a,b)=>a.day-b.day);
  return {
    day:s.day,shift:shift.id??null,title:shift.title??'柜台休息',brief:shift.brief??null,phase:s.phase,status,
    dayStatus:status,signs,returning:data.returningEnabled?returningView(s,data):null,shelf:data.shelfEnabled?shelfView(s,data):null,revision:s.revision,cash:s.cash,parts:s.parts,detained:s.heldByAudit.map(l=>({...l,name:dist(data.items,l.itemId)?.name??'争议旧物',options:[
      option('trade_claim','领回暂扣货',{id:l.id,cost:12,disabled:!live||s.day<=l.detainedDay||s.cash<12||mainStockCount(s)>=shelfCapacity(s),reason:s.day<=l.detainedDay?'下一班可办理':s.cash<12?'保管费不足':mainStockCount(s)>=shelfCapacity(s)?'主店库位已满':null,detail:'付保管费，仍要处理来路。'}),
    ]})),rent:rentOf(s,data),branchRent:networkRent(s,data.network),arrears:s.arrears,
    career:data.careerEnabled?careerView(s,data,SHOP_MAX_DAYS):null,network:networkView(s,{...data,mainCapacity:shelfCapacity(s),staffProtected:staffProtection(s,data,s.day,s.stock)},demand,SHOP_MAX_DAYS),mainStockCount:mainStockCount(s),stockLimit:shelfCapacity(s),displayLimit:displayCapacity(s),displayed,stock,offers,workshop:{pending:s.workshop,finished:s.workshopFinished},
    customers:buyers.map(x=>({...x,attempts:s.attempts[x.id]??0})),audit,demand,
    demandRows:Object.entries(demand).map(([id,percent])=>({id,name:categoryName(id),percent})),
    reputation:s.reputation,factionNames:notes,jobs,events,unlocks,ledger,receipts:s.ledger,result:s.result,options,
    pressure:pressureView(s,data,shift),route:routeView(s,data),sequel:data.sequelEnabled?sequelView(s,data):null,followups:[...followup(s,data),...(data.sequelEnabled?sequelFollowups(s,data):[])],errors:s.errors,warning:s.restoreWarning??null,
  };
}

export function serializeShop(state){
  return JSON.stringify({version:SHOP_VERSION,seed:state.seed,signature:state.signature,...(state.actions.some(a=>OWN(NETWORK_KEYS,a[0]))?{networkSignature:state.networkSignature}:{}),...(state.actions.some(a=>(OWN(CAREER_KEYS,a[0])||(typeof a[0]==='string'&&a[0].startsWith('trade_'))))?{careerRules:1}:{}),...(state.actions.some(a=>OWN(SHELF_KEYS,a[0]))?{shelfRules:1}:{}),...(state.actions.some(a=>OWN(RETURNING_KEYS,a[0]))?{returningRules:RETURNING_VERSION}:{}),...(state.actions.some(a=>OWN(SEQUEL_KEYS,a[0]))?{sequelRules:SEQUEL_VERSION}:{}),...(state.actions.some(needsNetworkChartRules)?{networkChartRules:NETWORK_CHART_RULES}:{}),...(state.actions.some(a=>OWN(ROUTE_KEYS,a[0]))?{routeRules:SHOP_ROUTE_VERSION}:{}),...(state.actions.some(a=>OWN(PRESSURE_KEYS,a[0]))?{pressureRules:PRESSURE_VERSION}:{}),...(state.actions.some(hasChainAction)?{pressureChainRules:PRESSURE_CHAIN_VERSION}:{}),actions:state.actions});
}
export function restoreShop(raw,data,options={}){
  const fresh=()=>createShop(data,options);
  if(raw===null||raw===undefined||raw==='')return fresh();
  if(typeof raw==='string'){
    if(raw.length>400*1024)return {...fresh(),restoreWarning:'旧账本过大，未读取。'};
    try{raw=JSON.parse(raw);}catch{return {...fresh(),restoreWarning:'旧账本无法读取。'};}
  }
  if(!obj(raw)||raw.version!==SHOP_VERSION||typeof raw.seed!=='string'||!Array.isArray(raw.actions)||raw.actions.length>SHOP_MAX_ACTIONS)
    return {...fresh(),restoreWarning:'旧账本版本或格式不兼容。'};
  let s=createShop(data,{seed:raw.seed});
  if(s.errors.length||raw.signature!==s.signature)return {...s,restoreWarning:'这本旧账的买卖规则已变化，不能将它静默重算。'};
  if(raw.actions.some(a=>Array.isArray(a)&&OWN(NETWORK_KEYS,a[0]))&&(!s.networkSignature||raw.networkSignature!==s.networkSignature))
    return {...s,restoreWarning:'街区经营规则不匹配，未重算原账。'};
  if(raw.actions.some(a=>Array.isArray(a)&&(OWN(CAREER_KEYS,a[0])||(typeof a[0]==='string'&&a[0].startsWith('trade_'))))&&(!data?.careerEnabled||raw.careerRules!==1))
    return {...s,restoreWarning:'事业账的规则版本不同，未重算原账。'};
  if(raw.actions.some(a=>Array.isArray(a)&&OWN(SHELF_KEYS,a[0]))&&(!data?.shelfEnabled||raw.shelfRules!==1))
    return {...s,restoreWarning:'货架摆放规则版本不同，未重算原账。'};
  if(raw.actions.some(a=>Array.isArray(a)&&OWN(RETURNING_KEYS,a[0]))&&(!data?.returningEnabled||raw.returningRules!==RETURNING_VERSION))
    return {...s,restoreWarning:'回访簿的规则版本不同，未重算原账。'};
  if(raw.actions.some(a=>Array.isArray(a)&&OWN(SEQUEL_KEYS,a[0]))&&(!data?.sequelEnabled||raw.sequelRules!==SEQUEL_VERSION))
    return {...s,restoreWarning:'续章规则版本不同，未重算原账。'};
  if(raw.actions.some(needsNetworkChartRules)&&(raw.networkChartRules!==NETWORK_CHART_RULES||!data?.network?.stops?.some(o=>o?.charted)))
    return {...s,restoreWarning:'外堤港图规则版本不同，未重算原账。'};
  if(raw.actions.some(a=>Array.isArray(a)&&OWN(ROUTE_KEYS,a[0]))&&(!catalog(data).routesEnabled||raw.routeRules!==SHOP_ROUTE_VERSION))
    return {...s,restoreWarning:'经营路线版本不同，未重算原账。'};
  if(raw.actions.some(a=>Array.isArray(a)&&OWN(PRESSURE_KEYS,a[0]))&&(data?.careerEnabled!==true||raw.pressureRules!==PRESSURE_VERSION))
    return {...s,restoreWarning:'港区变局版本不同，未重算原账。'};
  if(raw.actions.some(hasChainAction)&&raw.pressureChainRules!==PRESSURE_CHAIN_VERSION)
    return {...s,restoreWarning:'街坊往来簿的规则版本不同，未重算原账。'};
  for(const row of raw.actions){
    const a=expandAction(row), event=a&&applyShopAction(s,data,a);
    if(!event?.ok)return {...s,restoreWarning:'账册后段无法核对，已恢复到最近有效记录。'};
    s=event.state;
  }
  return s;
}

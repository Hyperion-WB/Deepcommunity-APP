import {ROUTE_PROFILES} from './shop-route-content.js';

export const SHOP_ROUTE_VERSION=1;
export const ROUTE_KEYS={
  route_start:['id'],route_upgrade:['id'],route_power:['id'],route_assess:['id'],
  route_work:['id','choiceId'],route_refine:['id'],route_deliver:['id','quoteRev'],route_parts:['id','quoteRev'],
};
const relevant=Object.freeze({
  salvage:['brass-rail','roller-cage','paddle-gasket'],
  water:['tea-kettle','valve-dial'],
  consign:['brass-token','quiet-film','ticket-fold'],
});
const profile=id=>ROUTE_PROFILES.find(r=>r.id===id);
const fromId=lot=>lot?.itemId?.replace(/^stock-/,'');
const itemFor=(data,lot)=>data.items.find(x=>x.id===lot.itemId);
const eligible=(lot,p)=>relevant[p.id].includes(fromId(lot));
const money=n=>n+' 银';
const validItem=(s,id)=>s.stock.find(l=>l.id===id&&!l.inWorkshop&&!l.branchId&&!l.sealed);
const fresh=(id,day)=>({id,started:day,power:3,upgraded:false,topped:0,queue:null,finished:null,used:0,sales:0,earnings:0,diagnostics:{},marked:{},notes:[]});
const RETAIL_MARKETS=Object.freeze([
  {label:'店面回款',bid:'走量收货人 · 莫京',days:0,extra:0},
  {label:'按原貌寄售',bid:'私藏买家 · 倪冬',days:2,extra:40},
]);
const mark=(r,day,line)=>({...r,notes:[...r.notes,{day,line}].slice(-12)});
const phaseError=s=>s.phase!=='open'?'打烊中，先开下一班。':null;
const available=r=>r.upgraded?2:1;
const waterCondition=(lot)=>((lot.acquired+(lot.itemId==='stock-valve-dial'?1:0))%3===0?'needs-calibration':'stable');
const FINISHING=Object.freeze({
  salvage:{label:'配对封装',name:'配对封装轨件',buyer:'支线备料 · 夏应',cost:18,parts:2,power:2,bonus:59,days:1},
  water:{label:'附上复验档',name:'带复验档的巡检仪',buyer:'外堤档房 · 傅桐',cost:16,parts:1,power:3,bonus:54,days:1},
});
const productFor=r=>r.id==='salvage'?'分拣合格件':'巡检合格仪';
const withLot=(s,lot,delta)=>s.stock.map(x=>x===lot?{...lot,...delta}:x);
const without=(s,lot)=>s.stock.filter(x=>x!==lot);
const offerShift=(s)=>s.day-s.route.started;
const canAfford=(s,cost)=>s.cash>=cost?null:'营运银不足。';
const capCash=(x)=>Math.min(100000,x);

export function routeEnabled(raw,items){
  return raw?.careerEnabled===true && ROUTE_PROFILES.every(p=>relevant[p.id].every(key=>items?.some(x=>x.id==='stock-'+key)));
}

// Stock may leave this room through a regular trade, repair, confiscation or transfer.
export function reconcileRouteStock(s,patch){
  if(!patch.route&&!patch.stock)return;
  const r=patch.route??s.route;
  if(!r)return;
  const stock=patch.stock??s.stock,p=profile(r.id),prior=r.marked;
  const diagnostics=Object.fromEntries(Object.entries(r.diagnostics).filter(([key])=>
    stock.some(l=>l.id===key&&!l.branchId&&!l.assembled&&!l.repaired&&!l.routeProduct)));
  const marked=p.id==='consign'?Object.fromEntries(stock.filter(l=>eligible(l,p)&&l.listed&&!l.branchId&&
    !l.inWorkshop&&!l.sealed&&!l.repaired&&!l.assembled).map(l=>[l.id,prior[l.id]??(patch.day??s.day)])):{};
  patch.route={...r,diagnostics,marked};
}

export function routeOffers(s){
  if(!s.route)return [];
  const r=profile(s.route.id);
  if(!r)return [];
  const i=offerShift(s)%r.offer.length, [a,b,x,y]=r.offer[i];
  return [[a,x],[b,y]].map(([item,ask],ix)=>({
    id:'practice-'+r.id+'-'+ix,itemId:'stock-'+item,ask,faction:r.faction,
    supplier:['清单供货 · '+r.title,'轮值交接 · '+r.title][ix],
    note:'路线专供，仍需辨真伪、核来路。',
  }));
}

export function nextRoute(s,stock,day){
  if(!s.route)return {stock};
  const r=s.route, max=r.upgraded?5:3, q=r.queue, notes={...r,power:Math.min(max,r.power+2),finished:null,used:0};
  if(!q||day<q.due)return {stock,route:notes};
  const original=stock.find(l=>l.id===q.lotId);
  const finished={lotId:q.lotId,day,name:q.name};
  const next=mark({...notes,queue:null,finished},day,q.name+'已交回原库位。来路没有改变。');
  if(!original)return {stock,route:next};
  return {route:next,stock:stock.map(l=>l===original?{...l,customName:q.name,routeProduct:r.id,routeOutlay:q.outlay,
    inWorkshop:false,assembled:true,repaired:true,...(q.premium?{routeStage:2}:{}),workshopDelta:r.id==='salvage'?22:18,finishedDay:day}:l)};
}

function workOptions(s,lot){
  const r=s.route,p=profile(r.id);
  const common=phaseError(s)??(!eligible(lot,p)?'这不是本路线的原料。':lot.known!=='clear'?'先核清原件来路。':
    lot.assembled||lot.repaired||lot.routeProduct?'只接未整备的原件。':r.queue?'路线工位已有在制货。':
    lot.listed?'先从展示架撤下。':null);
  if(p.id==='salvage')return [
    {id:'strip',label:'快拆换料',cost:0,parts:0,power:1,days:0,detail:'立即取出 3 枚修理件，原件拆掉且不返还。',reason:common??(s.parts>17?'修理件已满，先消耗库存。':null)},
    {id:'grade',label:'精分翻整',cost:9,parts:1,power:2,days:1,detail:'占一班工位，完工后可卖给工长；可与原件直接转卖比较差价。',reason:common},
  ].map(x=>withResources(s,x));
  if(p.id!=='water')return [];
  const needs=r.diagnostics[lot.id];
  return [
    {id:'calibrate',label:'标准校验',cost:8,parts:0,power:2,days:1,detail:'稳定设备隔一班交验。',reason:common??(!needs?'先做免费试台检查。':needs!=='stable'?'试台提示偏离，不能按标准校验交货。':null)},
    {id:'refit',label:'补校再交验',cost:12,parts:1,power:3,days:1,detail:'消耗 1 枚修理件，补校偏离设备。稳定设备不必用这道工序。',reason:common??(!needs?'先做免费试台检查。':needs!=='needs-calibration'?'试台稳定，走标准校验就可以。':null)},
  ].map(x=>withResources(s,x));
}
function withResources(s,x){
  return {...x,reason:x.reason??canAfford(s,x.cost)??(s.parts<x.parts?'修理件不足。':s.route.power<x.power?'余电不足。':x.days&&s.day+x.days>96?'账册没有下一班。':null)};
}

function finishing(s,lot){
  const r=s.route, x=FINISHING[r.id];
  if(!x)return null;
  const reason=phaseError(s)??(lot.known!=='clear'?'来路待核。':lot.routeProduct!==r.id?'先做完首道工序。':
    lot.routeStage===2?'已通过第二阶段。':lot.listed?'先从展示架撤下。':r.queue?'工位已有在制货。':null);
  return withResources(s,{...x,reason});
}

function offerFor(s,data,lot){
  const r=s.route,p=profile(r.id),item=itemFor(data,lot);
  if(!item||!eligible(lot,p))return null;
  const age=Math.max(0,s.day-(r.marked[lot.id]??s.day));
  const aged=p.id==='consign'&&age>=RETAIL_MARKETS[1].days;
  const premium=lot.routeStage===2&&lot.routeProduct===p.id?FINISHING[p.id]:null;
  const name=p.id==='consign'?RETAIL_MARKETS[+aged].bid:premium?.buyer??p.buyer;
  const ceiling=p.id==='consign'?(aged?Math.round(item.base*1.65)+RETAIL_MARKETS[1].extra:Math.round(item.base*.97)):
    (p.id==='salvage'?Math.round(item.base*1.42)+27:Math.round(item.base*1.43)+21)+(premium?.bonus??0);
  const payable=Math.min(ceiling,100000-s.cash);
  const reason=phaseError(s)??(payable<=0?'现银达到上限，先用掉一部分。':r.used>=available(r)?'这班的路线交货位已用完。':lot.known!=='clear'?'先查清这件货的来路。':
    p.id==='consign'?(lot.repaired||lot.assembled?'只收原貌，不接修过的件。':!lot.listed?'先在货架给买家留个展示位。':null):
    lot.routeProduct===p.id?null:'先完成本路线加工，再交给专门买主。');
  return {name,ceiling:payable,reason,aged,age,
    detail:p.id==='consign'?(aged?'原貌货已留够两班，收藏买家愿意加价。':'这班是走量价。原样连续摆满两班，收藏客才会开高价；撤展会重新计算。'):premium?'二道合格的专单，不占展示位。':'完成加工后可在当班直接交付，无须再占展示位。'};
}

export function applyRoute({state:s,data,action:a,act,track,reject}){
  if(s.phase!=='open')return reject(s,'打烊后不能变更经营路线。');
  const r=s.route;
  if(a.type==='route_start'){
    const p=profile(a.id);
    if(!p||r)return reject(s,'每本营业账只能选一条路线。普通柜台交易仍照常。');
    return track(s,data,act,'已登记「'+p.title+'」。柜台增加路线供货单；钱、旧合同和库存不变。',{route:fresh(p.id,s.day)});
  }
  if(!r)return reject(s,'请先登记一条经营路线。');
  const p=profile(r.id), update=(line,patch={},delta={},economics={})=>track(s,data,act,line,{...patch,
    route:mark({...r,...delta,diagnostics:delta.diagnostics??r.diagnostics},s.day,line)},economics);
  if(a.type==='route_upgrade'){
    if(a.id!==r.id||r.upgraded||r.sales<2||s.cash<70)return reject(s,'先完成两笔路线交货，再付 70 银扩充当班设备或预约。');
    return update('已增设「'+p.upgrade+'」；每班交货位增加到 2。'+(p.machine?'余电上限提高到 5。':''),{cash:s.cash-70},{upgraded:true,power:p.machine?Math.min(5,r.power+2):r.power},{expenses:70});
  }
  if(a.type==='route_power'){
    const max=r.upgraded?5:3;
    if(a.id!==r.id||!p.machine||r.topped===s.day||r.power>=max||s.cash<12)return reject(s,'本班每台仅一次付费补电；余电满时不收费。');
    return update('补进 '+Math.min(max-r.power,2)+' 格余电，支出 12 银。',{cash:s.cash-12},{power:Math.min(max,r.power+2),topped:s.day},{expenses:12});
  }
  if(a.type==='route_parts'){
    const amount=Math.min(47,100000-s.cash);
    if(r.id!=='salvage'||a.id!==r.id||r.used>=available(r)||s.parts<3||a.quoteRev!==s.revision||amount<=0)
      return reject(s,'需本班有效报价、3 枚修理件、未用交货位且未达现银上限。');
    return update('将 3 枚修理件交给轨边修理铺，到账 '+money(amount)+'。',{cash:s.cash+amount,parts:s.parts-3},
      {used:r.used+1,sales:r.sales+1,earnings:r.earnings+amount},{revenue:amount,trades:1});
  }
  const lot=validItem(s,a.id), item=lot&&itemFor(data,lot);
  if(!lot||!item||!eligible(lot,p))return reject(s,'货品不在主店后架、未完工，或与当前路线无关。');
  if(a.type==='route_assess'){
    if(r.id!=='water'||lot.known!=='clear'||lot.assembled||lot.repaired||r.diagnostics[lot.id])return reject(s,'来路核清的原件才可做一次试台。');
    const result=waterCondition(lot), report=result==='stable'?'稳定，做标准校验即可。':'偏离，须用一枚备件补校。';
    return update('试台结果：'+report,{}, {diagnostics:{...r.diagnostics,[lot.id]:result}});
  }
  if(a.type==='route_work'){
    const recipe=workOptions(s,lot).find(x=>x.id===a.choiceId);
    if(!recipe||recipe.reason)return reject(s,recipe?.reason??'当前路线没有该工序。');
    const resource={power:r.power-recipe.power};
    if(recipe.id==='strip')return update('快拆「'+item.name+'」；原件已经下账，收回 3 枚修理件。',{
      parts:s.parts+3,stock:without(s,lot),history:[...s.history,{day:s.day,itemId:item.id,stockId:lot.id,outcome:'disposed',amount:0}].slice(-144),
    },resource,{work:1});
    const name=productFor(r)+' · '+item.name;
    return update('已安排「'+recipe.label+'」。第 '+(s.day+recipe.days)+' 班开门完工。',{
      cash:s.cash-recipe.cost,parts:s.parts-recipe.parts,stock:withLot(s,lot,{inWorkshop:true,listed:false,held:true,price:0}),
    },{...resource,queue:{lotId:lot.id,name,due:s.day+recipe.days,outlay:recipe.cost}},{expenses:recipe.cost,work:1});
  }
  if(a.type==='route_refine'){
    const step=finishing(s,lot);
    if(!step||step.reason)return reject(s,step?.reason??'此路线不接二道加工。');
    const name=step.name+' · '+item.name;
    return update('「'+step.label+'」进了路线工位。另等一班，可交「'+step.buyer+'」。',{
      cash:s.cash-step.cost,parts:s.parts-step.parts,stock:withLot(s,lot,{inWorkshop:true,listed:false,held:true,price:0}),
    },{power:r.power-step.power,queue:{lotId:lot.id,name,due:s.day+1,outlay:(lot.routeOutlay??0)+step.cost,premium:true}},
    {expenses:step.cost,work:1});
  }
  if(a.type==='route_deliver'){
    const offer=offerFor(s,data,lot);
    if(!offer||offer.reason||a.quoteRev!==s.revision)return reject(s,offer?.reason??'报价已更新，请核对当前报价。');
    const amount=offer.ceiling;
    const diagnostics=Object.fromEntries(Object.entries(r.diagnostics).filter(([key])=>key!==lot.id));
    return update('「'+(lot.customName??item.name)+'」交给 '+offer.name+'，到账 '+money(amount)+'。',{
      cash:capCash(s.cash+amount),stock:without(s,lot),reputation:{...s.reputation,[p.faction]:Math.min(30,(s.reputation[p.faction]??0)+2)},
      history:[...s.history,{day:s.day,itemId:item.id,stockId:lot.id,outcome:'sold',amount}].slice(-144),
      sales:[...s.sales.filter(x=>x.day>=s.day-3),{day:s.day,category:item.category,risk:0,channel:'route',stockId:lot.id}],
    },{used:r.used+1,sales:r.sales+1,earnings:r.earnings+amount,diagnostics},{revenue:amount,trades:1});
  }
  return reject(s,'没有此经营路线操作。');
}

export function routeView(s,data){
  if(!data.routesEnabled)return null;
  const cmd=(type,id,label,reason,detail,extras={})=>({type,id,label,reason,detail,disabled:!!reason,...extras});
  const r=s.route, phase=phaseError(s);
  if(!r)return {profiles:ROUTE_PROFILES.map(p=>({...p,action:cmd('route_start',p.id,'登记'+p.title,phase,
    '永久选择本账簿的专线，不扣款或覆盖存档。',{confirm:true})}))};
  const p=profile(r.id), maxPower=r.upgraded?5:3;
  const lots=s.stock.filter(l=>!l.branchId&&eligible(l,p)).map(lot=>{
    const item=itemFor(data,lot), report=r.diagnostics[lot.id], quote=offerFor(s,data,lot), actions=[];
    const note=lot.sealed?'这件货已封存；先解除封存。':lot.inWorkshop?'在制，下一班查看。':
      (lot.known==='clear'?'来路已核清':'来路尚未核清')+' · 买入价 '+money(lot.paid??0)+
      (r.id==='water'&&report?' · '+(report==='stable'?'试台稳定':'待补校'):r.id==='consign'&&lot.listed?' · 连续陈列 '+(s.day-(r.marked[lot.id]??s.day))+' 班':'');
    if(!lot.inWorkshop&&!lot.sealed){
      if(r.id==='water'&&!lot.assembled&&!lot.repaired&&!report)actions.push(cmd('route_assess',lot.id,'免费试台',
        phase??(lot.known==='clear'?null:'先在货架查清原件来路。'),'决定是标准校验还是补校，不消耗电。'));
      if(!lot.routeProduct&&!lot.repaired&&!lot.assembled)for(const x of workOptions(s,lot))
        actions.push(cmd('route_work',lot.id,x.label,x.reason,x.detail+' 本次 '+(x.cost?'费用 '+money(x.cost)+'、':'')+x.power+' 格电'+(x.parts?'、'+x.parts+' 枚修理件':'')+'。',{choiceId:x.id,confirm:true}));
      if(lot.routeProduct===p.id&&lot.routeStage!==2){
        const next=finishing(s,lot);
        if(next)actions.push(cmd('route_refine',lot.id,next.label,next.reason,
          '再占用原库位和工位一班，交「'+next.buyer+'」多收 '+money(next.bonus)+'。消耗 '+next.parts+' 枚零件、'+next.power+' 格电。',{cost:next.cost,confirm:true}));
      }
      if(quote&&(r.id==='consign'||lot.routeProduct===p.id)){
        const net=quote.ceiling-(lot.paid??0)-(lot.routeOutlay??0);
        actions.push(cmd('route_deliver',lot.id,'交 '+quote.name+' · '+money(quote.ceiling),quote.reason,
          quote.detail+' 这件货净价差 '+(net>=0?'+':'')+net+' 银（不含店租、零件）。',{quoteRev:s.revision,confirm:true}));
      }
    }
    return {name:lot.customName??item.name,note,actions};
  });
  const powerActions=p.machine?[cmd('route_power',r.id,'补电两格',phase??(r.topped===s.day?'本班已补过电。':r.power>=maxPower?'余电已满。':canAfford(s,12)),
    '每班只能补电一次，余电不会超过上限。',{cost:12,confirm:true})]:[];
  const deskActions=[];
  if(r.id==='salvage')deskActions.push(cmd('route_parts',r.id,'交 3 枚修理件 · '+money(Math.min(47,100000-s.cash)),phase??(s.cash>=100000?'现银达到上限。':r.used>=available(r)?'当班交货位已用完。':s.parts<3?'还凑不齐 3 枚修理件。':null),
    '轨边修理铺收实料；这些零件之后不能再用于修理。',{quoteRev:s.revision,confirm:true}));
  if(!r.upgraded)deskActions.push(cmd('route_upgrade',r.id,'添置'+p.upgrade,phase??(r.sales<2?'先完成两笔路线交货。':canAfford(s,70)),
    '每班交货位 +1。'+(p.machine?'同时多两格余电容量。':''),{cost:70,confirm:true}));
  return {active:p,lots,power:r.power,maxPower,queue:r.queue,finished:r.finished,used:r.used,limit:available(r),total:r.sales,
    earnings:r.earnings,notes:r.notes,powerActions,deskActions};
}

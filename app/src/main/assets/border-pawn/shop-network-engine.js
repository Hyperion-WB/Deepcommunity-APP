// Shared counter network. This module contains only deterministic in-game state.
const by=(rows,id)=>rows?.find(x=>x.id===id);
const own=(o,k)=>Object.hasOwn(o,k);
const cap=(x,a,b)=>Math.min(b,Math.max(a,x));
const safeId=x=>typeof x==='string'&&/^[a-z0-9][a-z0-9_-]{0,119}$/i.test(x);
const whole=(x,a,b)=>Number.isSafeInteger(x)&&x>=a&&x<=b;
export const NETWORK_KEYS={
  network_visit:['id'],network_open:['id'],network_pause:['id'],network_chart:['id'],network_route_choice:['id','choiceId'],
  network_send:['id','stockId'],network_return:['id','stockId'],network_relay:['id','stockId','targetId'],
  network_sale:['id','stockId','quoteRev'],network_make:['id','lotIds'],
  network_restock_set:['id','stockId','targetId'],network_restock_cancel:['id'],
  network_staff_set:['id','stockId','targetId'],network_staff_cancel:['id'],
};
export function networkErrors(ex,base){
  if(!ex)return [];
  const {stops,branches,recipes,items}=ex;
  if(![stops,branches,recipes,items].every(Array.isArray))return ['缺少街区经营数据'];
  const unique=a=>new Set(a.map(x=>x?.id)).size===a.length&&a.every(x=>safeId(x?.id));
  if(![stops,branches,recipes,[...base,...items]].every(unique))return ['街区经营标识重复或无效'];
  const ids=new Set([...base,...items].map(x=>x.id));
  const i=(x,a,b,label)=>whole(x,a,b)?[]:[label];
  const errors=[];
  for(const stop of stops){
    errors.push(...i(stop.day,1,96,stop.id),...i(stop.cost,0,500,stop.id));
    if(!Array.isArray(stop.offers)||!stop.offers.length||!unique(stop.offers)||stop.offers.some(o=>!ids.has(o.itemId)||!whole(o.ask,1,25000)))errors.push('街区收货单无效：'+stop.id);
    if(stop.charted&&(!Array.isArray(stop.choices)||stop.choices.length!==2||!unique(stop.choices)||
      stop.choices.some(c=>!whole(c.cost,0,500)||!Array.isArray(c.offers)||c.offers.length!==3||
        new Set(c.offers).size!==3||!c.offers.every(o=>by(stop.offers,o)))))
      errors.push('外堤路线事件无效：'+stop.id);
  }
  for(const b of branches)if(!whole(b.day,1,96)||!whole(b.rent,0,200)||!whole(b.capacity,1,6)||!whole(b.cost,1,1000)||!whole(b.base,60,170)||!Array.isArray(b.wants)||b.wants.some(x=>!ids.has(x)&&![...base,...items].some(y=>y.category===x)))errors.push('分店规则无效：'+b.id);
  for(const r of recipes)if(!whole(r.day,1,95)||!whole(r.cost,0,3000)||!whole(r.parts,0,10)||!Array.isArray(r.inputs)||!r.inputs.length||r.inputs.length>3||r.inputs.some(x=>!ids.has(x))||!by(items,r.output)||r.inputs.includes(r.output))errors.push('加工工序无效：'+r.id);
  return errors;
}
export function networkFingerprint(ex){
  if(!ex)return null;
  // Chart issue IDs are immutable releases. Excluding opt-in routes/branches preserves the signed pre-chart journal.
  return JSON.stringify([ex.stops.filter(s=>!s.charted).map(s=>[s.id,s.day,s.cost,s.offers.map(o=>[o.id,o.itemId,o.ask,o.faction??null])]),ex.branches.filter(b=>!b.charted).map(b=>[b.id,b.day,b.cost,b.rent,b.capacity,b.wants,b.base]),ex.recipes.map(r=>[r.id,r.day,r.cost,r.parts,r.inputs,r.output]),ex.items.map(i=>[i.id,i.base,i.category])]);
}
export const newNetwork=()=>({trips:[],shipments:0,branches:{},finished:null,queue:null});
const net=s=>s.network??newNetwork();
const open=(s,b)=>net(s).branches[b.id]===true;
const live=s=>s.phase==='open';
const ISSUE='outer-1', CHART_DAY=6;
const hasChart=s=>net(s).chart===ISSUE;
const seenIn=(s,x)=>!x.charted||hasChart(s);
const chartReason=(s,ex)=>!ex.stops.some(x=>x.charted)?'该版本没有外堤资料':hasChart(s)?'外堤图已经摊开':!live(s)?'本班已打烊':s.day<CHART_DAY?'第 '+CHART_DAY+' 班可领图':null;
const choiceReason=(s,stop,choice)=>!live(s)||!hasChart(s)?'先营业并领取外堤港图':
  !net(s).trips.includes(stop.id)?'还没有到达这个地点':own(net(s).routeChoices??{},stop.id)?'此地点本班已经选过':
  s.cash<choice.cost?'看样费不足':null;
export function extraSourceOffers(s,ex){
  return (ex?.stops??[]).filter(x=>seenIn(s,x)&&net(s).trips.includes(x.id)).flatMap(x=>{
    const choice=x.charted?by(x.choices,net(s).routeChoices?.[x.id]):null;
    return (x.charted?(choice?.offers??[]).map(id=>by(x.offers,id)):stopOffers(x,s.day))
      .map(o=>({...o,id:'route-'+x.id+'-'+o.id,stopName:x.name}));
  });
}

const stopOffers=(x,day)=>{const from=Math.max(0,day-x.day)%x.offers.length;return [...x.offers.slice(from),...x.offers.slice(0,from)].slice(0,3);};
export const networkRent=(s,ex)=>(ex?.branches??[]).filter(b=>open(s,b)||net(s).branches['rented-'+b.id]===s.day).reduce((n,b)=>n+b.rent,0);
const onBranch=(s,b)=>s.stock.filter(l=>l.branchId===b.id);
const goodStock=l=>!l.inWorkshop&&!l.branchId&&!l.sealed;
const accepting=(b,item)=>item&&b.wants.some(w=>w===item.id||w===item.category);
const lotTitle=(l,items)=>l.customName??by(items,l.itemId)?.name??'旧物';
const readyForSale=(s,b,l,items)=>{
  const item=by(items,l.itemId);
  if(!live(s)||!open(s,b))return '分店已歇业';
  if(l.branchSentDay>=s.day)return '货正在路上，下班开柜到店';
  if(!accepting(b,item))return '这间分店的客人不收这一类货';
  if(l.known!=='clear')return '分店只卖来路核清的货';
  if(net(s).branches['sold-'+b.id]===s.day)return '这家分店本班已售一件';
  return null;
};
const priceFor=(s,b,l,items,demand)=>cap(Math.round((by(items,l.itemId).base+(l.assembled?(l.workshopDelta??0):l.repaired?(by(items,l.itemId).repair?.delta??0):0))*(b.base+cap(demand[by(items,l.itemId).category]??0,-35,45))/100),1,2000);
const visitReason=(s,x)=>!live(s)?'本班已打烊':!seenIn(s,x)?'先领取外堤港图':s.day<x.day?'第 '+x.day+' 班开放':net(s).trips.includes(x.id)?'本班已到访':net(s).trips.length>=2?'本班两次外出已用完':s.cash<x.cost?'路费不足':null;
const sendReason=(s,b,l,items)=>!live(s)||!open(s,b)?'分店未营业':!goodStock(l)?'货不在主店后架':l.listed?'请先从主店货架撤下':l.known!=='clear'?'先核清来路':!accepting(b,by(items,l.itemId))?'分店客群不收这类货':onBranch(s,b).length>=b.capacity?'分店已满':net(s).shipments>=2?'本班两次发货已用完':null;
const RELAY_FEE=6;
const relayReason=(s,from,to,lot,items)=>
  !live(s)||!open(s,from)||!open(s,to)?'两家分店都需营业':
  from.id===to.id||lot.branchId!==from.id?'货物不在发货柜':
  lot.branchSentDay>=s.day?'货还在路上，下一班到店':
  lot.known!=='clear'||lot.sealed||lot.inWorkshop?'只调拨已核清的分店现货':
  !accepting(to,by(items,lot.itemId))?'目标分店不收这类货':
  onBranch(s,to).length>=to.capacity?'目标分店已满':
  net(s).shipments>=2?'本班两次发货已用完':
  s.cash<RELAY_FEE?'运费需要 '+RELAY_FEE+' 银':null;
const recipeReason=(s,r,maxDay)=>!live(s)?'本班已打烊':s.day<r.day?'第 '+r.day+' 班开放':s.day>=maxDay?'没有下一班':!s.unlocked.includes('workbench')?'先开设修理台':s.workshop||net(s).queue?'工坊正占用':s.parts<r.parts?'修理件不足':s.cash<r.cost?'营运银不足':null;
const readyInput=l=>goodStock(l)&&!l.listed&&l.known==='clear';
const restockLotReason=(lot,b,items)=>
  !lot?'这件货已不在存货':
  !goodStock(lot)||lot.listed?'货已挂牌、封存、在制或不在总店后架':
  lot.known!=='clear'?'来路尚未核清':
  !accepting(b,by(items,lot.itemId))?'分店不收这类货':null;
const restockMatch=(lot,p)=>lot?.itemId===p.itemId&&Boolean(lot.repaired)===p.repaired&&
  Boolean(lot.assembled)===p.assembled&&(lot.routeProduct??null)===p.routeProduct;
const restockCheck=(s,plan,b,items,stock=s.stock)=>{
  if(!b||!open(s,b)||!seenIn(s,b))return '分店已停止营业';
  const lot=by(stock,plan.lotId);
  return restockLotReason(lot,b,items)??(!restockMatch(lot,plan)?'这件货已经过加工或换了形制':null);
};
const STAFF_RESERVE=1,SHIPPING_LIMIT=2;
const staffLabels={utility:'日用品',parts:'零配件',novelty:'手作杂件',archive:'旧档'};
const freshStaff=()=>({assignments:{},cursor:null,receipts:{}});
const clearStaff=(staff,b,day)=>{
  const assignments={...staff.assignments};
  delete assignments[b.id];
  return {...staff,assignments,receipts:{...staff.receipts,[b.id]:{day,line:'已撤下理货委托；货留在原处。'}}};
};
const staffCategories=(b,items)=>Array.from(new Set(items.filter(i=>accepting(b,i)).map(i=>i.category)))
  .map(id=>({id,label:own(staffLabels,id)?staffLabels[id]:id}));
const branchStock=(stock,b)=>stock.filter(l=>l.branchId===b.id);
const categoryOf=(items,lot)=>by(items,lot.itemId)?.category;
const staffMainEligible=(lot,s,items,protectedStock)=>goodStock(lot)&&!lot.listed&&lot.known==='clear'&&
  !lot.held&&!lot.repaired&&!lot.assembled&&!lot.routeProduct&&!s.route?.diagnostics?.[lot.id]&&
  s.network?.restock?.lotId!==lot.id&&
  !protectedStock?.(lot)&&categoryOf(items,lot);
const oldestFirst=(a,b)=>(a.acquired??0)-(b.acquired??0)||(a.id<b.id?-1:a.id>b.id?1:0);

// Explicit schedules first, then staff. One physical lot per assigned branch, a
// shared shipping cap, and a stable cursor so a busy first branch cannot starve later ones.
function applyOpeningStaff(s,items,day,result,networkData,staffProtection){
  const n=result.network, staff=n.staff;
  if(!staff||!networkData)return result;
  const branchOrder=networkData.branches;
  const last=branchOrder.findIndex(b=>b.id===staff.cursor);
  const order=last<0?branchOrder:[...branchOrder.slice(last+1),...branchOrder.slice(0,last+1)];
  const moves=[], statuses={}, receipts={...staff.receipts};
  const protectedStock=staffProtection?.(result.stock);
  let stock=result.stock, shipments=n.shipments, cursor=staff.cursor;
  for(const branch of order){
    const assignment=staff.assignments[branch.id];
    if(!assignment)continue;
    if(!open(s,branch)||!seenIn(s,branch)){statuses[branch.id]='分店未营业';continue;}
    const local=branchStock(stock,branch),{category,target}=assignment;
    if(local.filter(l=>categoryOf(items,l)===category).length>=target){
      statuses[branch.id]='本类库存已到门槛';continue;
    }
    if(local.length>=branch.capacity){statuses[branch.id]='分店货架满，留待下班';continue;}
    if(shipments>=SHIPPING_LIMIT){statuses[branch.id]='本班发货份额已用完，下班轮转';continue;}
    const free=stock.filter(l=>staffMainEligible(l,s,items,protectedStock)&&categoryOf(items,l)===category);
    const lot=free.length>STAFF_RESERVE?free.filter(l=>accepting(branch,by(items,l.itemId))).sort(oldestFirst)[0]:null;
    if(!lot){statuses[branch.id]='没有可代调的余货；总店保留至少一件同类可调现货';continue;}
    const name=lotTitle(lot,items);
    stock=stock.map(l=>l===lot?{...l,branchId:branch.id,branchSentDay:day-1}:l);
    shipments++;cursor=branch.id;
    const info={day,branchId:branch.id,branchName:branch.name,lotId:lot.id,name,line:'理货员把「'+name+'」送到'+branch.name+'。未支出、未出售。'};
    moves.push(info);receipts[branch.id]=info;statuses[branch.id]='本班已调入一件';
  }
  return {stock,network:{...n,shipments,staff:{...staff,cursor,receipts},staffShift:{day,shipments:moves,statuses}}};
}
function applyOpeningRestock(s,items,day,result,networkData){
  const n=result.network, plan=n.restock;
  if(!plan||!networkData)return result;
  const b=by(networkData.branches,plan.branchId);
  const lot=by(result.stock,plan.lotId);
  const why=restockCheck(s,plan,b,items,result.stock);
  if(why)return {...result,network:{...n,restock:null,restockReceipt:{day,branchId:plan.branchId,
    line:'未发货：「'+plan.name+'」'+why+'；计划已取消。'}}};
  if(result.stock.filter(l=>l.branchId===b.id).length>=plan.target)return result;
  return {stock:result.stock.map(l=>l===lot?{...l,branchId:b.id,branchSentDay:day-1}:l),
    network:{...n,shipments:n.shipments+1,restock:null,restockReceipt:{day,branchId:b.id,
      line:'「'+plan.name+'」已到'+b.name+'，未支出、未出售。'}}};
}
function inputSets(s,r){
  let sets=[[]];
  for(const id of r.inputs){
    const candidates=s.stock.filter(l=>l.itemId===id&&readyInput(l));
    sets=sets.flatMap(set=>candidates.filter(x=>!set.includes(x)).map(x=>[...set,x]));
  }
  // Inputs with the same type are interchangeable, but every physical lot is unique.
  return [...new Map(sets.map(rows=>[rows.map(l=>l.id).sort().join('|'),rows])).values()].slice(0,30);
}
export function afterNetworkDay(s,items,day,currentStock,networkData,staffProtected){
  const n=net(s), q=n.queue, fresh=hasChart(s)?{routeChoices:{}}:{};
  const opening=(stock,patch={})=>applyOpeningStaff(s,items,day,
    applyOpeningRestock(s,items,day,{stock,network:{...n,...fresh,trips:[],shipments:0,finished:null,...patch}},networkData),
    networkData,staffProtected);
  if(!q||q.due>day)return opening(currentStock);
  const input=currentStock.filter(l=>q.lotIds.includes(l.id)&&l.inWorkshop==='network');
  const primary=input.find(l=>l.id===q.lotIds[0]), item=by(items,q.output);
  if(input.length!==q.lotIds.length||!primary||!item)return opening(currentStock);
  const result={...primary,itemId:item.id,originItemId:primary.originItemId??primary.itemId,inputs:[...new Set(input.flatMap(l=>l.inputs??[l.itemId]))],paid:q.cost+input.reduce((sum,l)=>sum+l.paid,0),known:'clear',clues:[],inWorkshop:false,listed:false,repaired:true,assembled:true,workshopDelta:0,finishedDay:day,customName:item.name};
  return opening(currentStock.filter(l=>!q.lotIds.includes(l.id)||l.id===primary.id).map(l=>l.id===primary.id?result:l),
    {queue:null,finished:{name:item.name}});
}
export function applyNetwork({state:s,data,action:a,act,track,reject,demand,economics,maxDay,mainFull}){
  const ex=data.network;
  if(!ex||!live(s))return reject(s,'街区只在本班营业时间开放');
  const n=net(s);
  const done=(message,patch={},netPatch={},money={})=>track(s,data,act,message,{...patch,network:{...n,...netPatch}},money);
  if(a.type==='network_chart'){
    const reason=chartReason(s,ex);
    if(reason||a.id!==ISSUE)return reject(s,reason??'此版本的外堤图已停用');
    return done('领到外堤航线图。四处跑货地点已收入港图；有些地点在之后的班次开放。',{},{chart:ISSUE,routeChoices:{}});
  }
  if(a.type==='network_route_choice'){
    const x=by(ex.stops,a.id), c=x?.charted&&by(x.choices,a.choiceId);
    if(!c)return reject(s,'没有这项路线选择');
    const why=choiceReason(s,x,c);if(why)return reject(s,why);
    return done('已决定「'+c.label+'」。三份商单送到「柜台」，本班不能改选。',{cash:s.cash-c.cost},
      {routeChoices:{...n.routeChoices,[x.id]:c.id}},{expenses:c.cost});
  }
  if(a.type==='network_visit'){
    const x=by(ex.stops,a.id);if(!x)return reject(s,'地点无效');
    const reason=visitReason(s,x);if(reason)return reject(s,reason);
    return done('已到访'+x.name+(x.charted?'。先选走哪一个货台，再回柜台验货。':'。三份新货单已送到「柜台」，你可以先验货再买。'),{cash:s.cash-x.cost},{trips:[...n.trips,x.id]},{expenses:x.cost});
  }
  if(a.type==='network_make'){
    const r=by(ex.recipes,a.id);
    if(!r)return reject(s,'未找到工序');
    const why=recipeReason(s,r,maxDay);if(why)return reject(s,why);
    const ids=new Set(a.lotIds);
    if(!inputSets(s,r).some(x=>x.length===ids.size&&x.every(l=>ids.has(l.id))))return reject(s,'材料已变化；只能用主店后架、来路核清的货');
    return done('备料入台，下班开柜出成品。每件材料只扣一次。',{cash:s.cash-r.cost,parts:s.parts-r.parts,stock:s.stock.map(l=>ids.has(l.id)?{...l,inWorkshop:'network',listed:false,price:0}:l)},
      {queue:{name:by(data.items,r.output).name,due:s.day+1,lotIds:[...a.lotIds],output:r.output,cost:r.cost}},{expenses:r.cost,repairs:1});
  }
  const b=by(ex.branches,a.id);
  if(!b||!seenIn(s,b))return reject(s,'未找到分店；外堤分店需要港图');
  if(a.type==='network_open'){
    if(open(s,b)||s.day<b.day||(!own(n.branches,b.id)&&s.cash<b.cost))return reject(s,'分店已营业、尚未开放或余额不足');
    const paid=own(n.branches,b.id)?0:b.cost;
    return done((paid?'已拿到':'已重新启用')+b.name+'。按开门班次收租，库存与主店同一本账。',{cash:s.cash-paid},{branches:{...n.branches,[b.id]:true}},{expenses:paid});
  }
  if(a.type==='network_pause'){
    if(!open(s,b)||onBranch(s,b).length)return reject(s,'先取回分店的全部货物，再停业');
    const planned=n.restock?.branchId===b.id?n.restock:null;
    const staff=n.staff?.assignments[b.id]?clearStaff(n.staff,b,s.day):null;
    return done(b.name+'已停业。无需再付开设费；本班仍结当日已发生的店租。'+(planned?'这家店的补货计划已取消。':'')+(staff?'已撤下该柜的理货员。':''),{},
      {branches:{...n.branches,[b.id]:false,['rented-'+b.id]:s.day},...(planned?{
        restock:null,restockReceipt:{day:s.day,branchId:b.id,line:'分店暂停营业，「'+planned.name+'」补货计划已取消。'},
      }:{}) ,...(staff?{staff}:{})});
  }
  if(a.type==='network_staff_cancel'){
    if(!n.staff?.assignments[b.id])return reject(s,'这家店没有理货委托');
    return done('已撤下'+b.name+'的理货员，不改动现有存货。',{},{staff:clearStaff(n.staff,b,s.day)});
  }
  if(a.type==='network_staff_set'){
    if(!open(s,b)||s.day>=maxDay)return reject(s,'分店必须营业，而且要有下一班');
    const target=Number(/^target-([1-6])$/.exec(a.targetId)?.[1]??0);
    if(!whole(target,1,b.capacity))return reject(s,'补货门槛超出这家分店库位');
    const category=staffCategories(b,data.items).find(c=>c.id===a.stockId);
    if(!category)return reject(s,'该分店不收这个品类');
    const staff=n.staff??freshStaff(), prior=staff.assignments[b.id];
    if(prior?.category===category.id&&prior.target===target)return reject(s,'这家店已经按同一规则理货');
    return done('已给'+b.name+(prior?'调整':'分派')+'理货委托。下次开门开始检查，尚未移动货品。',{},{
      staff:{...staff,assignments:{...staff.assignments,[b.id]:{category:category.id,target}},
        receipts:{...staff.receipts,[b.id]:{day:s.day,line:'登记规则：'+category.label+'少于 '+target+' 件且有空位时，代调一件余货。'}}},
    });
  }
  if(a.type==='network_restock_cancel'){
    if(n.restock?.branchId!==b.id)return reject(s,'这家店没有待发补货计划');
    return done('已取消这份补货计划，货留在原处。',{},{
      restock:null,restockReceipt:{day:s.day,branchId:b.id,line:'手动取消「'+n.restock.name+'」补货计划。'},
    });
  }
  if(a.type==='network_restock_set'){
    if(!open(s,b)||s.day>=maxDay)return reject(s,'分店必须营业，而且要有下一班');
    if(n.restock)return reject(s,'同一间总店同时只安排一份补货；先取消原计划');
    const target=/^target-([1-6])$/.exec(a.targetId)?.[1]??0;
    if(!whole(Number(target),1,b.capacity))return reject(s,'补货门槛超出这家分店库位');
    const lot=by(s.stock,a.stockId), why=restockLotReason(lot,b,data.items);
    if(why)return reject(s,why);
    const name=lotTitle(lot,data.items);
    return done('已登记「'+name+'」补货计划。尚未发货，不扣钱、不成交。',{},{
      restock:{branchId:b.id,lotId:lot.id,itemId:lot.itemId,name,target:Number(target),
        repaired:Boolean(lot.repaired),assembled:Boolean(lot.assembled),routeProduct:lot.routeProduct??null},
    });
  }
  if(!open(s,b))return reject(s,'先开这家分店');
  const l=by(s.stock,a.stockId);if(!l)return reject(s,'此货已不在库存');
  const move=(patch)=>s.stock.map(o=>o===l?{...o,...patch}:o);
  if(a.type==='network_send'){
    const reason=sendReason(s,b,l,data.items);if(reason)return reject(s,reason);
    return done('已托运「'+lotTitle(l,data.items)+'」。下班开门到店，不会在主店重复出售。',{stock:move({branchId:b.id,branchSentDay:s.day})},{shipments:n.shipments+1});
  }
  if(l.branchId!==b.id)return reject(s,'此货不在这家分店');
  if(a.type==='network_relay'){
    const to=by(ex.branches,a.targetId);
    if(!to||!seenIn(s,to))return reject(s,'目标分店不存在或未开放');
    const why=relayReason(s,b,to,l,data.items);
    if(why)return reject(s,why);
    return done('「'+lotTitle(l,data.items)+'」已直送'+to.name+'，下一班到店。运费 '+RELAY_FEE+' 银。',
      {cash:s.cash-RELAY_FEE,stock:move({branchId:to.id,branchSentDay:s.day,branchRelayDay:s.day})},
      {shipments:n.shipments+1},{expenses:RELAY_FEE});
  }
  if(a.type==='network_return'&&l.branchRelayDay===s.day)return reject(s,'直送的货还在路上，下一班到店后再撤回');
  if(a.type==='network_return'&&mainFull)return reject(s,'主店库位已满，请先腾出一格');
  if(a.type==='network_return')return done('已调回主店后架。',{stock:move({branchId:null,branchSentDay:null})});
  if(a.type==='network_sale'){
    const why=readyForSale(s,b,l,data.items);
    if(why||a.quoteRev!==s.revision)return reject(s,why??'行情已更新，请重看报价');
    const cash=priceFor(s,b,l,data.items,demand);
    return done('分店售出「'+lotTitle(l,data.items)+'」，收回 '+cash+' 银。',{stock:s.stock.filter(x=>x!==l),...economics(l,cash)},
      {branches:{...n.branches,['sold-'+b.id]:s.day}},{revenue:cash,trades:1});
  }
  return reject(s,'分店不支持这项操作');
}
export function networkView(s,data,demand,maxDay){
  const ex=data.network;if(!ex)return null;
  const n=net(s), items=data.items, restock=n.restock;
  const activePlan=restock?{...restock,branchName:by(ex.branches,restock.branchId)?.name??'分店'}:null;
  return {
    staffShift:n.staffShift?.day===s.day?{day:s.day,shipments:n.staffShift.shipments}:null,
    chart:ex.stops.some(x=>x.charted)?{id:ISSUE,day:CHART_DAY,open:hasChart(s),reason:chartReason(s,ex)}:null,
    stops:ex.stops.filter(x=>seenIn(s,x)).map(x=>{
      const reason=visitReason(s,x), visited=n.trips.includes(x.id), selected=by(x.choices,n.routeChoices?.[x.id]);
      const names=rows=>rows.map(o=>({label:by(items,o.itemId)?.name??'旧物'}));
      return {...x,disabled:!!reason,reason,visited,selectedChoice:selected?.label,
        hasRouteEvent:!!x.charted,
        choices:x.charted?x.choices.map(c=>{const why=choiceReason(s,x,c);return {...c,reason:why,disabled:!!why,preview:names(c.offers.map(id=>by(x.offers,id)))};}):[],
        offers:names(x.charted?(selected?.offers??[]).map(id=>by(x.offers,id)):stopOffers(x,s.day))};
    }),
    branches:ex.branches.filter(b=>seenIn(s,b)).map(b=>{
      const isOpen=open(s,b), listed=onBranch(s,b),cost=own(n.branches,b.id)?0:b.cost;
      const reason=!live(s)?'本班已打烊':s.day<b.day?'第 '+b.day+' 班开放':s.cash<cost?'营运银不足':null;
      const planned=activePlan?.branchId===b.id?activePlan:null;
      const candidates=isOpen&&!activePlan?s.stock.filter(l=>!restockLotReason(l,b,items))
        .map(l=>({id:l.id,name:lotTitle(l,items)})):[];
      const staffPlan=n.staff?.assignments[b.id]??null;
      const candidateCounts=new Map();
      if(isOpen)for(const lot of s.stock)if(staffMainEligible(lot,s,items,data.staffProtected)&&accepting(b,by(items,lot.itemId))){
        const name=categoryOf(items,lot);candidateCounts.set(name,(candidateCounts.get(name)??0)+1);
      }
      return {...b,cost,open:isOpen,disabled:!!reason,reason,canPause:live(s)&&isOpen&&!listed.length,
        staff:{assignment:staffPlan,candidates:staffCategories(b,items).map(c=>({...c,eligible:candidateCounts.get(c.id)??0})),
          targets:Array.from({length:b.capacity},(_,i)=>i+1),reserve:STAFF_RESERVE,remaining:SHIPPING_LIMIT-n.shipments,
          disabled:!live(s)||!isOpen||s.day>=maxDay,
          reason:!live(s)?'本班已打烊':!isOpen?'分店未营业':s.day>=maxDay?'账簿没有下一班':null,
          receipt:n.staff?.receipts[b.id]??null,
          status:n.staff?.assignments[b.id]&&n.staffShift?.day===s.day&&n.staff?.receipts[b.id]?.day!==s.day?
            n.staffShift.statuses[b.id]??null:null},
        replenishment:{plan:planned,other:activePlan&&!planned?activePlan.branchName:null,
          receipt:n.restockReceipt?.branchId===b.id?n.restockReceipt:null,
          reason:!live(s)?'本班已打烊':!isOpen?'分店未营业':s.day>=maxDay?'账簿没有下一班':null,
          condition:planned?(restockCheck(s,planned,b,items)??(listed.length>=planned.target?'目前已够，暂时等到空位':'目前缺货，下个开柜检查')):null,candidates},
        listed:listed.map(l=>{const why=readyForSale(s,b,l,items);const relaying=l.branchRelayDay===s.day,canReturn=live(s)&&!relaying&&s.stock.filter(o=>!o.branchId).length<data.mainCapacity;
          const relays=ex.branches.filter(to=>to.id!==b.id&&seenIn(s,to)&&open(s,to)&&accepting(to,by(items,l.itemId))).map(to=>{
            const why=relayReason(s,b,to,l,items);
            return {id:to.id,name:to.name,fee:RELAY_FEE,estimate:priceFor(s,to,l,items,demand),disabled:!!why,reason:why};
          });
          return {id:l.id,name:lotTitle(l,items),canReturn,returnReason:relaying?'直送在途，下班到店':!canReturn&&live(s)?'主店库位已满，请先腾出一格':null,
            offer:priceFor(s,b,l,items,demand),canSell:!why,reason:why,relays};}),
        available:s.stock.filter(goodStock).filter(l=>accepting(b,by(items,l.itemId))).map(l=>{const why=sendReason(s,b,l,items);return {id:l.id,name:lotTitle(l,items),disabled:!!why,reason:why};})};
    }),
    recipes:ex.recipes.map(r=>{
      const reason=recipeReason(s,r,maxDay), sets=inputSets(s,r);
      return {...r,stage:ex.recipes.some(x=>r.inputs.includes(x.output))?2:1,outputName:by(items,r.output).name,
        inputs:r.inputs.map(id=>({id,name:by(items,id).name})),disabled:!!reason||!sets.length,reason:reason??(!sets.length?'主店后架没有足够已核清的原料':null),
        choices:sets.map(rows=>({stockIds:rows.map(l=>l.id),names:rows.map(l=>lotTitle(l,items)),disabled:!!reason,reason}))};
    }),
    queue:n.queue?{name:n.queue.name,due:n.queue.due}:null,finished:n.finished,visitsLeft:2-n.trips.length,shippingLeft:2-n.shipments,
  };
}

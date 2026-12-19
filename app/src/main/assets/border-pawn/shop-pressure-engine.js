// Explicitly opted-in fictional store disruptions. Dates are shifts, never wall-clock time.
export const PRESSURE_VERSION=1;
export const PRESSURE_KEYS={pressure_start:['id'],pressure_resolve:['id','choiceId']};
const LANES=Object.freeze({
  2:{type:'supply',title:'到货单少了一行',pay:13,alternate:5},
  5:{type:'buyer',title:'买家的采购令撤了',pay:11,alternate:0},
  9:{type:'demand',title:'码头同时卸了三船',pay:9,alternate:0},
  11:{type:'claims',title:'同一件货，两张认领单',pay:0,alternate:0},
  13:{type:'supply',title:'外堤转运停摆',pay:18,alternate:7},
});
const shifts=16;
const money=n=>n+' 银';
const labels={utility:'日用品',parts:'维修件',archive:'旧档',novelty:'手作杂件'};
const norm=x=>Array.isArray(x)?x:[];
const by=(xs,id)=>norm(xs).find(x=>x.id===id);
const safeFaction=x=>['locals','guild','outpost'].includes(x)?x:'locals';
const rank=(s,f)=>s.reputation[f]??0;
const optional=(type,id,label,reason,detail,extras={})=>({type,id,label,description:detail,detail,disabled:!!reason,reason,...extras});
const demandCategory=(data,base)=>by(data.items,norm(base.offers)[0]?.itemId??norm(base.offers)[0]?.item)?.category??'utility';
const fallbackNames={parts:'巡检备料·韦音',utility:'轮渡值班·简隼',novelty:'夜市摊主·关秋',archive:'旧纸收档·喻庭'};
const targetItem=(data,o)=>by(data.items,o?.itemId??o?.item);
const claimable=(lot,data)=>lot.known==='clear'&&!lot.listed&&!lot.inWorkshop&&!lot.branchId&&!lot.sealed&&by(data.items,lot.itemId);
export function nextPressure(s,data,day,stock){
  if(!s.pressure||LANES[(day-s.pressure.start)%shifts]?.type!=='claims')return {};
  const first=stock.filter(l=>claimable(l,data)).sort((a,b)=>a.acquired-b.acquired||(a.id<b.id?-1:a.id>b.id?1:0))[0];
  // A day's two slips refer to one object even if the player sells it by a regular route.
  return {pressure:{...s.pressure,claimTarget:{day,id:first?.id??null}}};
}


// Affected lot/buyer is derived from the authored schedule, for stable replay even when
// buying preceding goods, moving shelves, or resuming on another device.
function eventFor(s,data,base){
  if(!s.pressure)return null;
  const offset=s.day-s.pressure.start, lane=LANES[offset%shifts];
  if(!lane)return null;
  const goods=norm(base.offers), people=norm(base.customers);
  const common={...lane,id:'port-pressure-d'+s.day,day:s.day,choice:s.pressure.day===s.day?s.pressure.choice:null};
  if(lane.type==='supply'){
    const target=goods[0], item=targetItem(data,target);
    if(!target||!item)return null;
    const alternate=goods.filter(o=>(o.itemId??o.item)!==item.id).find(o=>targetItem(data,o)?.category===item.category)??goods[1];
    return {...common,target,item,alternateItem:targetItem(data,alternate)??item,
      faction:safeFaction(target.faction),detail:'「'+item.name+'」这一单今天不在通常的进货窗口。其他供货、路线专供与港口货单不受影响。'};
  }
  if(lane.type==='buyer'){
    const target=people[0];
    if(!target)return null;
    const wanted=norm(target.wants)[0], category=(by(data.items,wanted)?.category??wanted)??demandCategory(data,base);
    return {...common,target,category,faction:safeFaction(target.faction),
      detail:'「'+(target.name??'原买家')+'」今天的采购单作废。货仍在你的架上，其他买家照常。'};
  }
  if(lane.type==='claims'){
    const recorded=s.pressure.claim?.day===s.day?s.pressure.claim:null;
    if(recorded)return {...common,target:null,item:null,ownerPay:0,agencyPay:0,detail:recorded.detail};
    const key=s.pressure.claimTarget?.day===s.day?s.pressure.claimTarget.id:null;
    const target=key?s.stock.find(l=>l.id===key&&claimable(l,data)):null;
    if(!target)return null;
    const item=by(data.items,target.itemId), proof=norm(item.clues).find(c=>c.evidence==='clear'&&norm(target.clues).includes(c.id));
    const ownerPay=Math.max(0,Math.min(100000-s.cash,(target.paid??0)+8));
    const agencyPay=Math.max(0,Math.min(100000-s.cash,(target.paid??0)+35));
    return {...common,id:common.id+'-'+target.id,target,item,ownerPay,agencyPay,
      detail:'「'+(target.customName??item.name)+'」仍在后架。'+(proof?'你查过「'+proof.label+'」。':'你的账本已记下转手凭证。')+
      ' 原主人给出同号领取联；中转行带外箱签与临时担保，但没有原领取联。'};
  }
  const category=demandCategory(data,base);
  return {...common,category,faction:'locals',
    detail:(labels[category]??category)+'挤满市场。这一班常规估价少 18 个百分点；租金和旧账不变。'};
}

function choices(s,e){
  const blocked=fee=>s.phase!=='open'?'本班已结账。':e.choice?'这条快讯已经处理。':s.cash<fee?'现银不足；仍有免费做法。':null;
  const row=(id,label,fee,detail,confirm=true)=>optional('pressure_resolve',e.id,label,blocked(fee),detail,{choiceId:id,cost:fee||undefined,confirm});
  if(e.type==='supply')return [
    row('recover','找过桥运货',e.pay,'付 '+money(e.pay)+'让原物件从中转柜走，重新打开原供货单；不包含购货价。'),
    row('substitute','接临时替代货',e.alternate,'用 '+money(e.alternate)+'开替代单「'+e.alternateItem.name+'」，仍要自己验货再购买。'),
    row('wait','照常做别的买卖',0,'不付任何费用。原单本班不会回来，其他货单照常。',false),
  ];
  if(e.type==='buyer')return [
    row('reconnect','垫加签钱找回买主',e.pay,'付 '+money(e.pay)+'让原买家按六成五预算回柜台；其余验货要求不变。'),
    row('reroute','替街坊转交采购',0,'原买家继续缺席，本班新增一位要来路已核货的低价买手。若来货合适，可以直接出一件。',false),
    row('wait','把货留到下一班',0,'不付费，不自动出货。你还可以卖给其他买主。',false),
  ];
  if(e.type==='claims')return [
    {...row('return-owner','按同号领取联交回',0,'原主人补 '+money(e.ownerPay)+'。实物离开后架，档案站关系增加。'),reward:e.ownerPay},
    {...row('bonded','交中转行担保保管',0,'中转行付 '+money(e.agencyPay)+'。实物离店；因凭证不齐，未来复核会多 3 点风险。'),reward:e.agencyPay},
    row('wait','暂不交给任何人',0,'继续留在后架，不收钱、不收费，也不另占库位。',false),
  ];
  return [
    row('market','花银买一张共同摊位',e.pay,'恢复这一类正常估价。本班涨回 18 个百分点，未卖库存不扣钱。'),
    row('reroute','走街坊定向收货',0,'估价仍然偏低，新增一位按固定预算收来路已核同类货的买主。',false),
    row('wait','接受低行情',0,'保留现货等待：这轮跌价只到本班打烊。',false),
  ];
}

export function pressureOffers(s,data,base){
  const rows=norm(base.offers),e=eventFor(s,data,base);
  if(!e||e.type!=='supply'||e.choice==='recover')return rows;
  const next=rows.filter(o=>o.id!==e.target.id);
  if(e.choice==='substitute')next.unshift({id:'pressure-temp-stock',itemId:e.alternateItem.id,
    supplier:'临时过桥单 · 闻禾',faction:e.faction,ask:Math.max(1,Math.round(e.alternateItem.base*.78)),
    note:'短缺替代货；过桥费已经支付，货价另外计算。'});
  return next;
}

export function pressureClients(s,data,base){
  const rows=norm(base.customers),e=eventFor(s,data,base);
  if(!e||e.type==='supply'||e.type==='claims')return rows;
  const next=e.type==='buyer'?rows.filter(x=>x.id!==e.target.id):[...rows];
  if(e.type==='buyer'&&e.choice==='reconnect'){
    const budget=Math.max(1,Math.round((e.target.budget??120)*.65));
    next.unshift({...e.target,budget,note:'临时加签单；预算只剩 '+money(budget)+'。'});
  }
  if(e.choice==='reroute'){
    const category=labels[e.category]?e.category:'utility';
    next.unshift({id:'pressure-local-buyer',name:fallbackNames[category],faction:'locals',wants:[category],budget:e.type==='demand'?108:92,
      requiresEvidence:'clear',clearance:e.type==='buyer',note:e.type==='demand'?'定向收一件本类货，要求核清来路。':'帮忙消一件货，价低，但无需垫加签钱。'});
  }
  return next;
}

export function pressureDemand(s,data,base,category){
  const e=eventFor(s,data,base);
  return e?.type==='demand'&&e.category===category&&e.choice!=='market'?-18:0;
}

export function pressureView(s,data,base){
  if(!data.pressureEnabled)return null;
  const intro='挑战另开，不花菜园金币。只影响启用后的指定班次；货单或买家变动时也可以免费照常营业。';
  if(!s.pressure)return {active:false,intro,notices:[],event:null,actions:[
    optional('pressure_start','hardline','开启港区变局',s.phase!=='open'?'打烊后请开下一班。':s.day>94?'本册余量不足两班。':null,
      '本账簿选定后持续生效；从两班后开始，前面的交易不重算。',{confirm:true}),
  ]};
  const e=eventFor(s,data,base);
  const next=Array.from({length:shifts},(_,i)=>s.day+i+1).find(day=>LANES[(day-s.pressure.start)%shifts]);
  const forecast=next<=96?'下一次观察：第 '+next+' 班。':'本册之后没有预报。';
  return {active:true,intro,forecast,actions:[],notices:s.pressure.notices,
    event:e?{id:e.id,type:e.type,title:e.title,detail:e.detail,description:e.detail,due:s.day,resolved:!!e.choice,
      options:!e.choice&&s.phase==='open'?choices(s,e):[]}:null};
}

export function closePressure(s,data,base){
  const e=eventFor(s,data,base);
  if(!e||e.choice)return {};
  return {pressure:{...s.pressure,notices:[...s.pressure.notices,{day:s.day,line:'「'+e.title+
    '」随打烊结束；没有支付变局费用，余货继续留店。'}].slice(-14)}};
}

export function applyPressure({state:s,data,base,action:a,act,track,reject}){
  if(s.phase!=='open')return reject(s,'已打烊，请在开柜时处理港区快讯。');
  const pressure=s.pressure;
  if(a.type==='pressure_start'){
    if(a.id!=='hardline'||pressure||s.day>94)return reject(s,'已启用、挑战编号无效，或本册余量不足两班。');
    return track(s,data,act,'已开始留意港区变局。两班后会出现首条快讯；本班及旧交易不变。',{pressure:{start:s.day,day:0,choice:null,notices:[]}});
  }
  const e=eventFor(s,data,base);
  if(!e||e.id!==a.id||e.choice)return reject(s,'这条快讯不是当班未处理事件。');
  const c=choices(s,e).find(x=>x.choiceId===a.choiceId);
  if(!c||c.disabled)return reject(s,c?.reason??'这个做法不属于本班快讯。');
  if(e.type==='claims'){
    const lot=e.target, take=['return-owner','bonded'].includes(c.choiceId), clean=c.choiceId==='return-owner';
    const reward=take?(clean?e.ownerPay:e.agencyPay):0;
    const line=c.label+'：'+c.detail;
    return track(s,data,act,line,{
      ...(take?{cash:s.cash+reward,stock:s.stock.filter(l=>l!==lot),
        reputation:{...s.reputation,[clean?'outpost':'locals']:Math.min(30,rank(s,clean?'outpost':'locals')+(clean?2:1))},
        riskOffset:clean?s.riskOffset:Math.min(20,s.riskOffset+3),
        history:[...s.history,{day:s.day,itemId:lot.itemId,stockId:lot.id,outcome:clean?'returned':'sold',amount:reward}].slice(-144)}:{}),
      pressure:{...pressure,day:s.day,choice:c.choiceId,claim:{day:s.day,detail:e.detail},
        notices:[...pressure.notices,{day:s.day,line}].slice(-14)},
    },{revenue:reward,trades:+take});
  }
  const cost=c.cost??0, delta={substitute:1,reroute:1}[c.choiceId]??0;
  const faction=c.choiceId==='reroute'?'locals':e.faction;
  const gained=delta&&rank(s,faction)<30;
  const line=c.label+'：'+c.detail+(gained?' 关系 +1（'+(faction==='guild'?'商会':faction==='outpost'?'档案站':'街坊')+'）。':'');
  return track(s,data,act,line,{cash:s.cash-cost,
    ...(delta?{reputation:{...s.reputation,[faction]:Math.min(30,rank(s,faction)+1)}}:{}),
    pressure:{...pressure,day:s.day,choice:c.choiceId,notices:[...pressure.notices,{day:s.day,line}].slice(-14)},
  },{expenses:cost});
}

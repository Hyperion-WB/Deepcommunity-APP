// Explicitly opted-in fictional store disruptions. Dates are shifts, never wall-clock time.
export const PRESSURE_VERSION=1;
export const PRESSURE_CHAIN_VERSION=1;
export const hasChainAction=row=>Array.isArray(row)&&row[0]==='pressure_resolve'&&
  typeof row[1]==='string'&&row[1].startsWith('port-chain-');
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

const bounded=(date)=>date<=96;
const appendNote=(notices,day,line)=>[...notices,{day,line}].slice(-14);
const dayKey=(day,key)=>'d'+day+'-'+key;
function chainEvent(s,baseEvent){
  const p=s.pressure;
  if(!p||baseEvent)return null;
  const c=p.chain;
  if(!c){
    const offset=(s.day-p.start)%shifts;
    if(s.day>92||![1,7,15].includes(offset))return null;
    return {id:'port-chain-enroll-d'+s.day,kind:'enroll',title:'开一本街坊往来簿',
      detail:'另行开启跨班回访：你今天实际收货、交货或保留的票据，会让下一班出现不同的人。没做的货不扣款，支线可忽略。',day:s.day};
  }
  if(c.resolved?.day===s.day)return {...c.resolved,choice:'resolved'};
  const t=c.ticket;
  if(!t||s.day<t.due||s.day>t.until)return null;
  const id='port-chain-'+t.kind+'-d'+t.origin;
  const ev={id,kind:t.kind,t,title:'',detail:'',day:t.until};
  if(t.kind==='supply-verified')return {...ev,title:'闻禾再来补一张长期供货单',
    detail:'第 '+t.origin+' 班，你确实收下并核清了替代货。闻禾愿以更低的过桥批价留同类原单；不预扣货款。'};
  if(t.kind==='supply-fallback')return {...ev,title:'旧收货单到了自提柜',
    detail:'上一班没有交回核清的替代收据。现有一张平价原货自提单，只开放本班；照常逐件验货，不强买。'};
  if(t.kind==='buyer-delivered')return {...ev,title:'街坊把交货联带给了邻铺',
    detail:'只有真正完成第 '+t.origin+' 班那笔街坊交货，才收到这张介绍。新买手预算更高，两班内只向你的柜台看核清货。'};
  if(t.kind==='buyer-missed')return {...ev,title:'街坊留了最后一张采购便条',
    detail:'上次开了门路，却没有实际交货。对方没罚钱，只愿按较低预算再来本班一次。'};
  return {...ev,title:'中转行回寄了缺页的担保联',
    detail:'你已把真实货件交中转行，不能第二次卖。可付少量档费补录复核；也可留下原风险，照常经营。'};
}

function chainChoices(s,e){
  const blocked=fee=>s.phase!=='open'?'本班已结账。':e.choice?'这一笔已经处理。':s.cash<fee?'现银不足；也可以免费略过。':null;
  const option=(choiceId,label,detail,{fee=0,confirm=true,effects=[]}={})=>optional('pressure_resolve',e.id,label,blocked(fee),detail,
    {choiceId,cost:fee||undefined,confirm,effects});
  if(e.kind==='enroll')return [option('enroll','登记街坊往来簿','只影响登记之后的实际交易，不改先前的班次或存档。')];
  const skip=option('skip','不接这张回执','不扣钱、不动库存；该单不会继续追你。',{confirm:false});
  if(e.kind==='supply-verified')return [
    option('open','接两班供应联','接下来两班，柜台多一张同类原单，八折于通常的替代供货底价；每班一件，选货时才按见到的价格付。',{effects:[{label:'供货',value:'本班与下班 · 各一件'}]}),skip];
  if(e.kind==='supply-fallback')return [
    option('open','开一班原货自提单','只开放本班的一件原货；价格高于拿着核清回执时的供应联。不扣开单费。',{effects:[{label:'供货',value:'仅本班 · 一件'}]}),skip];
  if(e.kind==='buyer-delivered'||e.kind==='buyer-missed'){
    const good=e.kind==='buyer-delivered';
    return [option('open',good?'接下邻铺采购介绍':'请原买手再看一班',
      (good?'两班，每班':'仅本班，')+'一位专买核清同类货的客人，'+(good?'上限 132 银，按品相还价。':'上限 84 银，按品相还价。')+'不自动出货。',
      {effects:[{label:'采购',value:good?'两班 · 预算上限 132 银':'一班 · 预算上限 84 银'}]}),skip];
  }
  const risk=Math.min(2,Math.max(0,s.riskOffset));
  if(!risk)return [
    {...option('settle','补录担保联','档簿未余风险扣分，不收档费。'),disabled:true,reason:'这条额外风险已经消退。'},
    skip];
  return [option('settle','付档费补录担保联','交档后本店当前复核风险降低 '+risk+'；原来的交付和账目都保留。',
    {fee:9,effects:[{label:'稽查',value:'复核风险 −'+risk}]}),skip];
}

function scheduleChain(s,e,choiceId){
  const c=s.pressure.chain;
  if(!c||!bounded(s.day+1))return c;
  const due=s.day+1, plan={origin:s.day,due,until:due+1};
  if(e.type==='supply')return {...c,ticket:{...plan,kind:'supply-open',itemId:e.item.id,faction:e.faction,
    wantsVerification:choiceId==='substitute'}};
  if(e.type==='buyer'&&choiceId==='reroute')return {...c,ticket:{...plan,kind:'buyer-open',category:labels[e.category]?e.category:'utility'}};
  if(e.type==='claims'&&choiceId==='bonded')return {...c,ticket:{...plan,kind:'claim-review',until:due}};
  return c;
}

function finishChain(s,p){
  const c=p.chain,t=c?.ticket;
  if(!t||t.origin!==s.day)return p;
  if(t.kind==='supply-open'){
    const verified=t.wantsVerification&&s.stock.some(l=>l.id==='lot-'+dayKey(s.day,'pressure-temp-stock')&&l.known==='clear');
    return {...p,chain:{...c,ticket:{...t,kind:verified?'supply-verified':'supply-fallback'}}};
  }
  if(t.kind==='buyer-open'){
    const filled=s.served.includes(dayKey(s.day,'pressure-local-buyer'));
    return {...p,chain:{...c,ticket:{...t,kind:filled?'buyer-delivered':'buyer-missed'}}};
  }
  return p;
}

function applyChain({state:s,data,action:a,act,track,reject},e){
  const old=s.pressure, chain=old.chain;
  if(!e||a.id!==e.id||e.choice)return reject(s,'这条回执不是当班未处理来信。');
  const c=chainChoices(s,e).find(x=>x.choiceId===a.choiceId);
  if(!c||c.disabled)return reject(s,c?.reason??'这个做法不属于这张回执。');
  const fee=c.cost??0, line=c.label+'：'+c.detail,
    resolved={id:e.id,kind:e.kind,title:e.title,detail:e.detail,day:s.day};
  if(e.kind==='enroll')return track(s,data,act,line,{pressure:{...old,chain:{started:s.day,ticket:null,window:null,resolved},
    notices:appendNote(old.notices,s.day,line)}});
  let window=chain.window;
  if(c.choiceId==='open'){
    const good=e.kind==='supply-verified'||e.kind==='buyer-delivered';
    window={origin:e.t.origin,kind:e.kind.startsWith('supply-')?'supplier':'buyer',from:s.day,until:s.day+(good?1:0),good,
      itemId:e.t.itemId,category:e.t.category,faction:e.t.faction};
  }
  return track(s,data,act,line,{cash:s.cash-fee,
    ...(c.choiceId==='settle'?{riskOffset:Math.max(0,s.riskOffset-2)}:{}),
    pressure:{...old,chain:{...chain,ticket:null,window,resolved},notices:appendNote(old.notices,s.day,line)},
  },{expenses:fee});
}

function liveWindow(s,kind){
  const w=s.pressure?.chain?.window;
  return w?.kind===kind&&w.from<=s.day&&s.day<=w.until?w:null;
}
function appendSupply(s,data,rows){
  const w=liveWindow(s,'supplier'),item=w&&by(data.items,w.itemId);
  return item?[...rows,{id:'pressure-chain-supply',itemId:item.id,supplier:w.good?'闻禾 · 回执批供':'外堤 · 原货自提',
    ask:Math.max(1,Math.round(item.base*(w.good ? .62 : .88))),faction:w.faction}]:rows;
}
function appendBuyer(s,rows){
  const w=liveWindow(s,'buyer');
  return w?[...rows,{id:'pressure-chain-buyer-'+w.origin,name:w.good?'邻铺采购 · 伍宁':'街坊最后一单 · 简隼',
    faction:'locals',wants:[w.category],budget:w.good?132:84,requiresEvidence:'clear',note:'先验来路，照常在货架报价。'}]:rows;
}

export function pressureOffers(s,data,base){
  const rows=norm(base.offers),e=eventFor(s,data,base);
  if(!e||e.type!=='supply'||e.choice==='recover')return appendSupply(s,data,rows);
  const next=rows.filter(o=>o.id!==e.target.id);
  if(e.choice==='substitute')next.unshift({id:'pressure-temp-stock',itemId:e.alternateItem.id,
    supplier:'临时过桥单 · 闻禾',faction:e.faction,ask:Math.max(1,Math.round(e.alternateItem.base*.78)),
    note:'短缺替代货；过桥费已经支付，货价另外计算。'});
  return appendSupply(s,data,next);
}

export function pressureClients(s,data,base){
  const rows=norm(base.customers),e=eventFor(s,data,base);
  if(!e||e.type==='supply'||e.type==='claims')return appendBuyer(s,rows);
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
  return appendBuyer(s,next);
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
  const e=eventFor(s,data,base), follow=chainEvent(s,e);
  const nextBase=Array.from({length:shifts},(_,i)=>s.day+i+1).find(day=>LANES[(day-s.pressure.start)%shifts]);
  const scheduled=s.pressure.chain?.ticket?.due;
  const next=scheduled>s.day?Math.min(nextBase,scheduled):nextBase;
  const forecast=next<=96?'下一次观察：第 '+next+' 班。':'本册之后没有预报。';
  return {active:true,intro,forecast,actions:[],notices:s.pressure.notices,
    event:e?{id:e.id,type:e.type,title:e.title,detail:e.detail,description:e.detail,due:s.day,resolved:!!e.choice,
      options:!e.choice&&s.phase==='open'?choices(s,e):[]}:follow?
      {id:follow.id,type:'follow-up',title:follow.title,detail:follow.detail,description:follow.detail,due:follow.day,
        resolved:!!follow.choice,options:!follow.choice&&s.phase==='open'?chainChoices(s,follow):[]}:null};
}

export function closePressure(s,data,base){
  const e=eventFor(s,data,base);
  if(!s.pressure)return {};
  let p=finishChain(s,s.pressure);
  const follow=chainEvent(s,e);
  if(follow&&!follow.choice&&p.chain?.ticket&&s.day>=p.chain.ticket.until){
    p={...p,chain:{...p.chain,ticket:null},notices:appendNote(p.notices,s.day,'「'+follow.title+'」已经过期，未扣款、未移走存货。')};
  }
  if(e&&!e.choice)p={...p,notices:appendNote(p.notices,s.day,'「'+e.title+'」随打烊结束；没有支付变局费用，余货继续留店。')};
  return p===s.pressure?{}:{pressure:p};
}

export function applyPressure({state:s,data,base,action:a,act,track,reject}){
  if(s.phase!=='open')return reject(s,'已打烊，请在开柜时处理港区快讯。');
  const pressure=s.pressure;
  if(a.type==='pressure_start'){
    if(a.id!=='hardline'||pressure||s.day>94)return reject(s,'已启用、挑战编号无效，或本册余量不足两班。');
    return track(s,data,act,'已开始留意港区变局。两班后会出现首条快讯；本班及旧交易不变。',{pressure:{start:s.day,day:0,choice:null,notices:[]}});
  }
  const e=eventFor(s,data,base);
  if(a.id.startsWith('port-chain-'))return applyChain({state:s,data,action:a,act,track,reject},chainEvent(s,e));
  if(!e||e.id!==a.id||e.choice)return reject(s,'这条快讯不是当班未处理事件。');
  const c=choices(s,e).find(x=>x.choiceId===a.choiceId);
  if(!c||c.disabled)return reject(s,c?.reason??'这个做法不属于本班快讯。');
  const chain=scheduleChain(s,e,c.choiceId), chainPatch=chain?{chain}:{};
  if(e.type==='claims'){
    const lot=e.target, take=['return-owner','bonded'].includes(c.choiceId), clean=c.choiceId==='return-owner';
    const reward=take?(clean?e.ownerPay:e.agencyPay):0;
    const line=c.label+'：'+c.detail;
    return track(s,data,act,line,{
      ...(take?{cash:s.cash+reward,stock:s.stock.filter(l=>l!==lot),
        reputation:{...s.reputation,[clean?'outpost':'locals']:Math.min(30,rank(s,clean?'outpost':'locals')+(clean?2:1))},
        riskOffset:clean?s.riskOffset:Math.min(20,s.riskOffset+3),
        history:[...s.history,{day:s.day,itemId:lot.itemId,stockId:lot.id,outcome:clean?'returned':'sold',amount:reward}].slice(-144)}:{}),
      pressure:{...pressure,...chainPatch,day:s.day,choice:c.choiceId,claim:{day:s.day,detail:e.detail},
        notices:[...pressure.notices,{day:s.day,line}].slice(-14)},
    },{revenue:reward,trades:+take});
  }
  const cost=c.cost??0, delta={substitute:1,reroute:1}[c.choiceId]??0;
  const faction=c.choiceId==='reroute'?'locals':e.faction;
  const gained=delta&&rank(s,faction)<30;
  const line=c.label+'：'+c.detail+(gained?' 关系 +1（'+(faction==='guild'?'商会':faction==='outpost'?'档案站':'街坊')+'）。':'');
  return track(s,data,act,line,{cash:s.cash-cost,
    ...(delta?{reputation:{...s.reputation,[faction]:Math.min(30,rank(s,faction)+1)}}:{}),
    pressure:{...pressure,...chainPatch,day:s.day,choice:c.choiceId,notices:[...pressure.notices,{day:s.day,line}].slice(-14)},
  },{expenses:cost});
}

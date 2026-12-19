import {ROUTE_KEYS,routeEnabled} from './shop-route-engine.js';
import {renderShopRoute} from './shop-route-ui.js';
import {renderShopPressure} from './shop-pressure-ui.js';
import {renderShelfBoard} from './shop-shelf-ui.js';
import {renderShopCareer} from './shop-career-ui.js';
import {renderPortWalk} from './shop-port-walk.js';
import {renderShopNetwork} from './shop-network-ui.js';
import {createShop,restoreShop,applyShopAction,getShopView,serializeShop} from './shop-engine.js';

const tabs={counter:'柜台',stock:'货架',route:'经营路线',patrons:'回访簿',sequel:'续章',market:'街区',network:'港口经营',career:'事业',books:'账簿'};
const actLabels={inspect_offer:'验货',buy:'买入',stock_inspect:'复检',display:'挂牌',unlist:'撤下',repair:'修理',start_work:'送进工作台',dispose:'清仓处理',sell:'成交',pay_arrears:'补缴欠租',unlock:'升级',accept_job:'接受委托',fulfill_job:'交付委托',choose_event:'选择',trade_sign:'挂店招',trade_seal:'付费封存',trade_release:'拆封签',trade_shade:'暗窗出货',trade_mislabel:'错标出货',trade_claim:'领回暂扣货',close_day:'打烊结账',next_day:'次日开店'};
const risky=new Set(['buy','sell','dispose','start_work','pay_arrears','unlock','fulfill_job','close_day','trade_sign','trade_seal','trade_shade','trade_mislabel','trade_claim']);
const intents=new Set(['buy','sell','close_day','next_day','fulfill_job']);
const artSlots={watch:0,radio:1,beacon:2,logbook:3,lens:4,battery:5,key:6,tin:7,map:8,token:9,musicbox:10,compass:11,lamp:2,relay:5,ticket:3,glass:4,sensor:11,badge:9};
const propSlots={'stock-overalls-ball':0,'stock-fizz-frog':1,'stock-muted-block':2,'stock-short-meeting':9,'stock-empty-refill':10,'stock-slow-bell':11,'stock-paper-fern':6};
const commandFields={inspect_offer:['id','clueId'],buy:['id','quoteRev'],stock_inspect:['id','clueId'],display:['id','price'],unlist:['id'],repair:['id'],start_work:['id'],hold:['id'],dispose:['id'],sell:['id','customerId','ask','quoteRev'],pay_arrears:['amount'],unlock:['id'],accept_job:['id'],fulfill_job:['id','stockId'],choose_event:['id','choiceId'],trade_sign:['id'],trade_seal:['id'],trade_release:['id'],trade_shade:['id','quoteRev'],trade_mislabel:['id','quoteRev'],trade_claim:['id'],close_day:[],next_day:[],side_work:[],sequel_start:['id'],sequel_choose:['id'],returning_enable:['id'],returning_reply:['id'],...ROUTE_KEYS};
const amount=v=>Number.isFinite(v)?String(v)+' 银':'—';
const arr=v=>Array.isArray(v)?v:[];
const labelOf=v=>typeof v==='string'?v:v?.label??v?.name??v?.title??v?.message??v?.description??'';
const tags={utility:'日用品',parts:'零配件',novelty:'手作杂件',archive:'旧档',clear:'来路已核',unverified:'尚未核查',missing:'凭证缺失',disputed:'来路存疑',repair:'修理物资',relay:'通讯遗物',medical:'医疗用品',records:'纸档',household:'生活物件',tools:'工具',optics:'光学器材',scrap:'废旧零件',locals:'街坊',guild:'行会',outpost:'港务',port:'港务',street:'街坊',docks:'码头'};
const term=s=>tags[s]??s;

export function mountShop({root,key='border-pawn',slot=0,storage=globalThis.localStorage,catalog,onClose}={}){
  if(!root)throw new TypeError('缺少当铺工作区');
  const ns=key+':shop:'+slot;
  const doc=root.ownerDocument;
  const itemNames=new Map(arr(catalog?.items??catalog?.SHOP_ITEMS).map(item=>[item.id,item.name]));
  const displayName=v=>itemNames.get(v)??term(v);
  const el=(p,t,value,cl)=>{
    const node=doc.createElement(t);
    if(value!==undefined&&value!==null&&value!=='')node.textContent=String(value);
    if(cl)node.className=cl;
    p.append(node);
    return node;
  };
  function button(p,value,click,{primary=false,disabled=false,focus,nav=false,pressed}={}){
    const b=el(p,'button',value,nav?'':('bp-btn'+(primary?' is-primary':'')));
    b.type='button';b.disabled=!!disabled;b.addEventListener('click',click);
    if(focus)b.dataset.bpFocus=focus;
    if(pressed!=null)b.setAttribute('aria-pressed',String(pressed));
    return b;
  }
  let notice='',pane='counter',confirm=null,disposed=false,readOnly=false,portPos=null,portExpanded=false,tabMotion=null;
  const read=()=>{
    try{
      const raw=storage?.getItem(ns);
      if(raw){
        const restored=restoreShop(raw,catalog);
        if(restored?.ok===false)throw new Error('save invalid');
        const loaded=restored?.state??restored;
        if(loaded){
          if(loaded.restoreWarning){
            readOnly=true;notice=loaded.restoreWarning+' 为保留原有记录，此页只供预览，不会覆盖存档。';
          }
          return loaded;
        }
        throw new Error('save invalid');
      }
    }catch{readOnly=true;notice='这份本地账簿无法读取。为保留原有记录，此页只供预览，不会覆盖存档。';}
    return createShop(catalog,{seed:'shop-room-'+slot});
  };
  let state=read();
  const shell=el(root,'div',null,'bp-living');
  shell.setAttribute('aria-label','长线经营当铺');
  const top=el(shell,'header',null,'bp-top');
  const topLine=el(top,'div',null,'bp-topline');
  el(topLine,'p','边境港 / 独立经营账簿','bp-kicker');
  let unmount;
  const close=button(topLine,'返回原当铺',()=>{unmount();onClose?.();},{focus:'close'});
  close.className='bp-close';
  const heading=el(top,'h2','靠这间铺子过活');
  heading.tabIndex=-1;
  const summary=el(top,'p');
  const stat=el(shell,'div',null,'bp-status');
  const nav=el(shell,'nav',null,'bp-tabbar');
  nav.setAttribute('aria-label','经营房间');
  const navButtons={};
  for(const [id,name] of Object.entries(tabs)){if(id==='network'&&!catalog?.network||id==='career'&&!catalog?.careerEnabled||id==='route'&&!routeEnabled(catalog,[...arr(catalog?.items??catalog?.SHOP_ITEMS),...arr(catalog?.network?.items)])||id==='patrons'&&!catalog?.returningEnabled||id==='sequel'&&!catalog?.sequelEnabled)continue;navButtons[id]=button(nav,name,()=>selectPane(id),{nav:true,focus:'pane-'+id});}
  const live=el(shell,'p',null,'bp-live');
  live.role='status';
  const area=el(shell,'div',null,'bp-area');
  const viewport=doc.defaultView;
  const reduce=viewport?.matchMedia?.('(prefers-reduced-motion: reduce)');
  const narrow=viewport?.matchMedia?.('(max-width: 640px)');
  // A scroll or interaction owns the surface immediately; the effect never consumes input.
  shell.addEventListener('wheel',stopTabMotion,{passive:true});
  area.addEventListener('pointerdown',stopTabMotion,{passive:true});
  area.addEventListener('touchmove',stopTabMotion,{passive:true});
  reduce?.addEventListener?.('change',stopTabMotion);
  const skinWatch=viewport?.MutationObserver?new viewport.MutationObserver(()=>{
    if(doc.body.dataset.mode!=='pixel')stopTabMotion();
  }):null;
  skinWatch?.observe(doc.body,{attributes:true,attributeFilter:['data-mode']});
  function stopTabMotion(){
    const previous=tabMotion;
    tabMotion=null;
    if(previous){
      previous.onfinish=null;
      previous.cancel();
    }
  }
  function selectPane(id,focus='pane-'+id,reveal=false){
    if(disposed||!navButtons[id])return;
    if(pane===id&&!confirm){
      restoreFocus(focus);
      return;
    }
    const switched=pane!==id;
    confirm=null;pane=id;
    render(focus);
    if(reveal)shell.querySelector('[data-bp-focus="pressure:heading"]')?.scrollIntoView({block:'start'});
    if(switched)animateTab();
  }
  function animateTab(){
    if(readOnly||doc.body.dataset.mode!=='pixel'||reduce?.matches||typeof area.animate!=='function')return;
    // Animate the newly selected surface only. No copies of the old panel, changes to
    // scroll position, height interpolation or tricks around action confirmations.
    const dy=narrow?.matches?4:7;
    const effect=area.animate([
      {opacity:.82,transform:'translate3d(0,'+dy+'px,0)'},
      {opacity:1,transform:'translate3d(0,0,0)'},
    ],{duration:narrow?.matches?163:190,easing:'cubic-bezier(.2,.7,.24,1)'});
    effect.id='border-pawn-shop-tab';
    tabMotion=effect;
    effect.onfinish=()=>{if(tabMotion===effect)tabMotion=null;};
  }
  const desc=(p,v)=>{const msg=labelOf(v);if(msg)el(p,'p',msg,'bp-muted');};
  const panel=(p,k,title)=>{const node=el(p,'section',null,'bp-panel');if(k)el(node,'p',k,'bp-kicker');el(node,'h3',title);return node;};
  const dormant=(p,txt)=>el(p,'p',txt,'bp-muted');
  function perform(action, focus){
    if(disposed||readOnly)return;
    const oldPane=pane;
    const result=applyShopAction(state,catalog,action);
    notice=typeof result.message==='string'?result.message:(result.ok?'记入账簿。':'这笔操作没有执行。');
    if(result.ok){
      try{
        if(!storage)throw new Error('storage unavailable');
        storage.setItem(ns,serializeShop(result.state));
      }catch{
        notice='这笔操作未执行：暂时无法保存账簿。请确认存档可写后重试。';
        confirm=null;render(focus);return;
      }
      state=result.state;
      if(action.type==='next_day')pane='counter';
      if(action.type==='close_day')pane='books';
    }
    confirm=null;render(focus);
    if(result.ok&&oldPane!==pane&&(action.type==='close_day'||action.type==='next_day'))animateTab();
  }
  const toAction=o=>{
    const action={type:o.type};
    for(const field of commandFields[o.type]??[])if(o[field]!=null)action[field]=o[field];
    return action;
  };
  function options(parent,list,context={}){
    const collection=arr(list).filter(o=>o?.type&&(!context.skip||!context.skip.has(o.type)));
    if(!collection.length)return;
    const group=el(parent,'div',null,'bp-choices'+(context.compact?' bp-compact':''));
    for(const o of collection){
      const optionNode=el(group,'div',null,'bp-option'+(o.type==='buy'?' bp-purchase':''));

      const action=toAction(o);
      const id=o.type+':'+(o.id??context.id??'')+':'+(o.clueId??o.customerId??o.choiceId??o.stockId??'');
      const title=o.label??actLabels[o.type]??'执行';
      const editedAsk=confirm?.id===id?confirm.action?.ask:undefined;
      const cash=o.type==='buy'||o.type==='display'?o.price:o.type==='sell'?(editedAsk??o.ask):o.amount??o.cost;
      const caption=title+(Number.isFinite(cash)&&!title.includes(String(cash))?' · '+amount(cash):'');
      if(['display','sell'].includes(o.type)&&confirm?.id!==id&&!o.disabled&&!readOnly){
        const listing=o.type==='display';
        const form=el(optionNode,'form',null,'bp-price');
        const label=el(form,'label',listing?'挂牌价（营运银）':'给这位买家的报价（营运银）');
        const input=el(label,'input');
        input.type='number';input.required=true;input.min=String(o.min??1);input.max=String(o.max??9999);input.step='1';input.inputMode='numeric';input.value=String((listing?o.price:o.ask)??1);
        const submit=button(form,title,()=>{}, {focus:id});submit.type='submit';
        form.addEventListener('submit',e=>{
          e.preventDefault();
          const price=input.valueAsNumber;
          if(!Number.isSafeInteger(price))return;
          if(listing)perform({...action,price},id);
          else{confirm={id,action:{...action,ask:price}};render('confirm-'+id);}
        });
      }else if(confirm?.id===id){
        const wrap=el(optionNode,'div',null,'bp-line');
        el(wrap,'p','确认'+caption+'？','bp-muted');
        const row=el(wrap,'div',null,'bp-row');
        button(row,'确认'+title,()=>perform(confirm?.action??action,id),{primary:true,focus:'confirm-'+id});
        button(row,'取消',()=>{confirm=null;render(id);},{focus:'cancel-'+id});
      }else{
        button(optionNode,caption,()=>{
          if(o.confirm||risky.has(o.type)){confirm={id};render('confirm-'+id);}else perform(action,id);
        },{primary:intents.has(o.type),disabled:readOnly||o.disabled===true,focus:id});
      }
      if(o.reason)desc(optionNode,o.reason);
      if(o.detail&&!['inspect_offer','stock_inspect'].includes(o.type))desc(optionNode,o.detail);
      if(Number.isFinite(o.costParts))desc(optionNode,'消耗 '+o.costParts+' 修理件'+(Number.isFinite(o.delta)?' · 估值 '+(o.delta>=0?'+':'')+o.delta+' 银':''));
    }
  }
  function optionsIn(p,obj,skip){
    options(p,obj?.options,{id:obj?.id,skip});
  }
  function lineList(p,list,empty){
    if(!arr(list).length)return dormant(p,empty);
    const ul=el(p,'ul',null,'bp-log');
    for(const row of list){const value=labelOf(row);if(value)el(ul,'li',value);}
  }
  function evidence(p,clues){
    for(const clue of arr(clues)){
      if(!clue||typeof clue==='string')continue;
      const opened=clue.revealed===true||clue.inspected===true||clue.discovered===true||clue.visible===true;
      if(opened){
        const note=el(p,'div',null,'bp-line');
        el(note,'strong',clue.label??'已验线索');
        desc(note,clue.detail??clue.text);
      }
    }
  }
  const itemTitle=(where,item,title)=>{
    const line=el(where,'div',null,'bp-item-title');
    const bespoke=Object.hasOwn(propSlots,item.itemId);
    if(bespoke||Object.hasOwn(artSlots,item.art)){
      const i=bespoke?propSlots[item.itemId]:artSlots[item.art];
      const art=el(line,'span',null,'bp-item-art'+(item.itemId==='stock-overalls-ball'?' bp-ball-art':bespoke?' bp-prop-art':''));
      art.setAttribute('aria-hidden','true');
      if(item.itemId!=='stock-overalls-ball')art.style.backgroundPosition=(i%4*100/3)+'% '+(Math.floor(i/4)*50)+'%';
    }
    el(line,'h4',title);
  };
  const metric=(p,name,text)=>{
    const box=el(p,'div',null,'bp-stat');el(box,'small',name);el(box,'strong',text);
  };
  function render(focus){
    stopTabMotion();
    const v=getShopView(state,catalog);
    if(!v)return;
    if(v.errors?.length){readOnly=true;notice='经营目录暂不可用，此页不会写入账簿。';}
    summary.textContent=v.brief??'收货、验货、摆上货架。每一笔交易都会留到下一天。';
    stat.replaceChildren();
    metric(stat,'经营进度','第 '+(v.day??1)+' 天'+(v.phase==='settlement'?' · 已打烊':v.dayStatus==='inspecting'?' · 有核查':v.dayStatus==='overdue'?' · 有欠款':''));
    metric(stat,'店里现银',amount(v.cash));
    metric(stat,'主店库位',(v.mainStockCount??arr(v.stock).length)+' / '+(v.stockLimit??'—'));
    metric(stat,'店租 / 欠款',amount(v.rent)+' / '+amount(v.arrears));
    for(const [id,b] of Object.entries(navButtons))b.setAttribute('aria-pressed',String(pane===id));
    live.textContent=notice||'营运银与菜园金币、旧柜台存档彼此独立。';
    area.replaceChildren();
    if(pane==='route'&&v.route){
      renderShopRoute({area,route:v.route,el,panel,desc,button,options,go:id=>selectPane(id)});
      restoreFocus(focus);
      return;
    }
    if(pane==='career'&&v.career){
      renderShopCareer({doc,parent:area,view:readOnly?{...v,phase:'settlement'}:v,perform,verify:verifyNetwork,el,button});
      restoreFocus(focus);
      return;
    }
    if(pane==='network'&&v.network){
      const safeView=readOnly?{...v,phase:'settlement'}:v;
      const map=renderPortWalk({parent:area,view:safeView.network,el,button,verify:verifyNetwork,position:portPos,onMove:pos=>{portPos=pos;},startOpen:portExpanded,onOpen:flag=>{portExpanded=flag;}});
      renderShopNetwork({doc,parent:area,view:safeView,perform,verify:verifyNetwork,el,button,goCounter:()=>selectPane('counter')});
      if(focus?.startsWith('network:map:')&&!map?.open&&map)map.open=true;
      restoreFocus(focus);
      return;
    }
    const grid=el(area,'div',null,'bp-panels');
    const left=el(grid,'div',null,'bp-stack'),right=el(grid,'div',null,'bp-stack');
    const service=new Set(['close_day','next_day','pay_arrears']);
    if(pane==='counter'){
      const counter=panel(left,v.title??'街口营业','今日柜台');
      if(v.route&&!v.route.active){
        button(counter,'选择经营路线',()=>selectPane('route'),{primary:true,focus:'route-entry'});
      }else if(v.route?.active){
        el(counter,'p','正在经营 · '+v.route.active.title,'bp-chip');
      }
      if(v.pressure)renderShopPressure({parent:counter,pressure:v.pressure,view:v,el,button,perform,verify:verifyNetwork,readOnly});
      for(const line of arr(v.followups))desc(counter,line);
      if(v.errors?.length)desc(counter,'经营目录暂不可用，请返回稍后重试。');
      if(!arr(v.offers).length)dormant(counter,v.phase==='settlement'?'店门已经关了，到账簿开下一天。':'当前没人带货来。可以先去货架或街区看看。');
      for(const offer of arr(v.offers)){
        const row=el(counter,'article',null,'bp-line');
        itemTitle(row,offer,offer.name??'待验货品');desc(row,[offer.stopName,offer.supplier,offer.condition].filter(Boolean).join(' · '));if(offer.bought)dormant(row,'已收货，去货架查看。');desc(row,offer.description);desc(row,offer.provenanceLabel);
        if(Number.isFinite(offer.price))el(row,'p','卖家开价 '+amount(offer.price),'bp-chip');
        evidence(row,offer.clues);
        options(row,offer.options,{id:offer.id,compact:true});
      }
      const demand=panel(right,'来客名录','谁在找货');
      if(v.returning){
        const waiting=v.returning.stories.filter(story=>story.statusKind==='invited').length;
        button(demand,waiting?'回访簿 · '+waiting+' 位客人等答复':'打开回访簿',()=>selectPane('patrons'));
      }
      if(!arr(v.customers).length)dormant(demand,'还没有新的来客。');
      for(const c of arr(v.customers)){
        const row=el(demand,'article',null,'bp-line');
        el(row,'h4',c.name??'来客');desc(row,arr(c.wants).map(displayName).join('、'));desc(row,c.description??c.note);
        if(Number.isFinite(c.budget))desc(row,'预算至 '+amount(c.budget));
        if(c.used)desc(row,'这位客人今天已成交。');
        else if(c.blocked)desc(row,'当前关系尚未达到来客要求。');
        optionsIn(row,c);
      }
      const context=panel(right,'开门与交班','本日安排');
      options(context,arr(v.options).filter(o=>service.has(o.type)));
      desc(context,'验货不等于购入。先看看来客找什么，再决定货值不值得压在库里。当天卖不掉的货会留到明天，仓位和欠租不会清零。');
      options(context,arr(v.options).filter(o=>!service.has(o.type)&&!['unlock','accept_job','fulfill_job','choose_event'].includes(o.type)));
    }else if(pane==='sequel'&&v.sequel){
      const story=v.sequel;
      const chapter=panel(left,'停风以后 / 柜台续章',story.title??'停风后的旧账');
      chapter.classList.add('bp-sequel-chapter');
      if(story.chapter)el(chapter,'p','续章 · '+story.chapter,'bp-chip');
      if(!story.chapter&&story.enabled&&v.day<story.startsDay)el(chapter,'p','第 '+story.startsDay+' 班开篇','bp-chip');
      desc(chapter,story.brief??story.info);
      if(typeof story.status==='string')desc(chapter,story.status);
      options(chapter,story.choices??story.actions??arr(v.options).filter(o=>o.type?.startsWith('sequel_')));
      if(story.enabled){
        button(chapter,'回柜台看新商单',()=>selectPane('counter'));
        button(chapter,'查看本班账目',()=>selectPane('books'));
      }
      const journal=panel(right,'多班次 / 同一间铺子','续章记录');
      const records=arr(story.history??story.records??story.receipts);
      if(!records.length)dormant(journal,'尚无续章回执。原有交易、库存与租约不会被重置。');
      for(const record of records){
        const row=el(journal,'article',null,'bp-line');
        if(Number.isFinite(record.day))el(row,'p','第 '+record.day+' 班','bp-kicker');
        desc(row,record.message??record.text??record.title??record);
      }
    }else if(pane==='patrons'&&v.returning){
      const r=v.returning;
      const book=panel(left,'货换了主人，收据还在','回访簿');
      desc(book,r.info);
      options(book,r.actions);
      for(const story of r.stories){
        const row=el(book,'article',null,'bp-line bp-patron-story');
        el(row,'h4',story.title);
        el(row,'p',story.status,'bp-chip');
        desc(row,story.note);
        if(story.visitDay&&['scheduled','invited','accepted'].includes(story.statusKind))
          desc(row,'第 '+story.visitDay+' 班起 · 截止第 '+story.due+' 班');
        if(story.expected)desc(row,'寻找「'+story.expected+'」 · '+story.expectedCondition);
        options(row,story.actions);
        if(story.statusKind==='accepted'&&v.phase==='open')
          button(row,'去货架看看',()=>selectPane('stock'));
      }
      const receipts=panel(right,'把每次交接留在账上','回访记录');
      if(!r.receipts.length)dormant(receipts,'这里暂时没有回执。普通交易和剧情委托仍可以照常做。');
      for(const e of r.receipts) {
        const row=el(receipts,'article',null,'bp-line');
        el(row,'p','第 '+e.day+' 班','bp-kicker');desc(row,e.message);
      }
    }else if(pane==='stock'){
      if(v.shelf)renderShelfBoard({doc,parent:left,view:readOnly?{...v,phase:'settlement'}:v,perform,el,button});
      const st=panel(left,'立起来看','在库货品');
      desc(st,'已摆进展示格 '+(v.displayed??0)+' / '+(v.displayLimit??'—')+'。挂牌不会立即成交；先比较来客需求和来路。');
      if(!arr(v.stock).length)dormant(st,'架上空着，去柜台收第一件货。');
      for(const item of arr(v.stock)){
        const row=el(st,'article',null,'bp-line');
        itemTitle(row,item,item.name??'柜内货物');desc(row,[term(item.category),item.condition].filter(Boolean).join(' · '));
        desc(row,item.description);if(typeof item.provenanceLabel==='string')desc(row,'来路：'+item.provenanceLabel);
        el(row,'p',item.sealed?'封存待核':item.inWorkshop?'工作台制作中':item.branchId?'存于分店':item.listed?'挂牌价 '+amount(item.price):'未挂牌','bp-chip');
        if(Number.isFinite(item.paid))desc(row,'收货成本 '+amount(item.paid));
        evidence(row,item.clues);optionsIn(row,item);
      }
      const ws=panel(right,'店内设备','修理和升级');
      metric(ws,'修理件库存',String(v.parts??0));
      if(v.workshop?.pending)desc(ws,(v.workshop.pending.name??'改装货品')+' · 第 '+v.workshop.pending.due+' 天完成，仍占用原库位。');
      if(v.workshop?.finished)desc(ws,(v.workshop.finished.name??'改装货品')+' 已完成，可在货架查看。');
      for(const u of arr(v.unlocks)){
        const box=el(ws,'article',null,'bp-line');el(box,'h4',u.name??u.title??u.label??'设施');desc(box,u.description??u.note);
        if(u.owned||u.unlocked)dormant(box,'已启用');
        if(u.type)options(box,[u]);else optionsIn(box,u);
      }
      options(ws,arr(v.options).filter(o=>o.type==='unlock'&&!arr(v.unlocks).some(u=>u.id===o.id)));
    }else if(pane==='market'){
      const market=panel(left,'隔窗听市','街区行情');
      if(!arr(v.demandRows).length)lineList(market,v.demand,'今天还没有行情。');
      for(const {name:category,percent:level} of arr(v.demandRows)){
        const row=el(market,'div',null,'bp-line');el(row,'strong',term(category));desc(row,typeof level==='number'?(level===0?'需求平稳':(level>0?'需求走高 ':'需求偏低 ')+(level>0?'+':'')+level+'%'):labelOf(level));
      }
      const jobs=panel(left,'答应前看清期限','委托与交付');
      if(!arr(v.jobs).length)dormant(jobs,'今天还没有委托。');
      for(const j of arr(v.jobs)){
        const row=el(jobs,'article',null,'bp-line');el(row,'h4',j.title??j.name??'委托');desc(row,j.description??j.brief??j.note);if(Number.isFinite(j.reward?.cash))desc(row,'完成得 '+amount(j.reward.cash)+(j.reward.parts?' · '+j.reward.parts+' 修理件':''));if(Number.isFinite(j.duration))desc(row,'领取后 '+j.duration+' 天内交付');
        if(Number.isFinite(j.due))desc(row,'第 '+j.due+' 天到期');optionsIn(row,j);
      }
      if(v.signs?.length){
        const signBoard=panel(right,'陈列带来不同客人','经营店招');
        desc(signBoard,'每天只能挂一块牌。没有合适的在架货时，买主不会上门。');
        for(const sign of v.signs){
          const row=el(signBoard,'article',null,'bp-line');el(row,'h4',sign.name);desc(row,sign.detail);optionsIn(row,sign);
        }
      }
      const ev=panel(right,'街面来信','今日事件');
      if(!arr(v.events).length)dormant(ev,'今天街面平静。');
      for(const e of arr(v.events)){
        const row=el(ev,'article',null,'bp-line');el(row,'h4',e.title??'街区事件');desc(row,e.description??e.brief??e.note);optionsIn(row,e);
      }
      const rep=panel(right,'做生意靠往来','街区信用');
      for(const [key,value] of Object.entries(v.reputation??{}))desc(rep,term(key)+'：'+String(value));
      options(rep,arr(v.options).filter(o=>['accept_job','fulfill_job','choose_event'].includes(o.type)&&![...arr(v.jobs),...arr(v.events)].some(u=>u.id===o.id)));
    }else{
      const books=panel(left,'一笔一记','经营账簿');
      if(v.result){
        const r=v.result;
        const report=el(books,'div',null,'bp-line');
        el(report,'h4',r.title??'日结回执');desc(report,r.message??r.story);
        for(const [name,entry] of [['收入',r.revenue],['支出',r.expenses],['店租',r.rent],['欠租',r.arrears],['净额',r.net]])if(Number.isFinite(entry))desc(report,name+' · '+amount(entry));
        if(r.inspection){
          desc(report,labelOf(r.inspection)||'已完成日终检查');
          if(Number.isFinite(r.inspection.fine))desc(report,'检查费用 · '+amount(r.inspection.fine));
        }
        if(r.newArrears>0)desc(report,'本日新增欠租 · '+amount(r.newArrears)+'；货品保留在库。');
        if(arr(r.expired).length)desc(report,'本日超期委托 · '+r.expired.length+' 份');
        if(Number.isFinite(r.stockCount))desc(report,'带到下一天 · '+r.stockCount+' 件货');
        const seized=arr(r.confiscated??r.inspection?.confiscated??r.inspection?.seized);
        if(seized.length)desc(report,'检查扣留：'+seized.map(x=>labelOf(x)||String(x)).join('、'));
      }
      const logs=arr(v.ledger);
      if(!logs.length)dormant(books,'还没发生交易。收货或成交后，流水会记在这里。');
      else for(const entry of logs.slice(-15).reverse()){
        const row=el(books,'div',null,'bp-line');
        el(row,'p',labelOf(entry)||actLabels[entry.type]||(Number.isFinite(entry.net)?'营业日结':'柜台流水'));
        const info=[Number.isFinite(entry.day)?'第 '+entry.day+' 天':'', Number.isFinite(entry.amount)?amount(entry.amount):'', Number.isFinite(entry.net)?'净额 '+amount(entry.net):''].filter(Boolean);
        if(info.length)desc(row,info.join(' · '));
      }
      const staffed=v.network?.staffShift;
      const deliveries=arr(staffed?.shipments);
      if(deliveries.length){
        const dispatch=panel(right,'只调度现货，不动账款','分店代管回执');
        el(dispatch,'p','第 '+staffed.day+' 班 · 已到 '+deliveries.length+' 件','bp-chip');
        const list=el(dispatch,'ul',null,'bp-log');
        for(const delivery of deliveries)if(delivery?.line)el(list,'li',delivery.line);
        button(dispatch,'去港口经营查看',()=>selectPane('network'),{focus:'staff-ledger-network'});
      }
      const administration=panel(right,'租约与检查','打烊和账单');
      if(v.pressure?.active)renderShopPressure({
        parent:administration,pressure:v.pressure,view:v,mode:'books',el,button,readOnly,
        goCounter:()=>selectPane('counter','pressure:heading',true),
      });
      for(const record of arr(v.detained)){
        const retained=el(administration,'article',null,'bp-line');el(retained,'h4','暂扣 · '+record.name);optionsIn(retained,record);
      }
      if(v.branchRent>0)desc(administration,'本班店租含分店 '+amount(v.branchRent)+'。');
      options(administration,arr(v.options).filter(o=>service.has(o.type)));
      if(v.audit?.scheduled){
        el(administration,'p',v.audit.title??'今日有来路检查','bp-chip');
        if(Number.isFinite(v.audit.risk))desc(administration,'当前风险 '+v.audit.risk+' · 免罚阈值 '+v.audit.threshold);
        if(v.audit.fine>0)desc(administration,'按当前状态预计罚款 '+amount(v.audit.fine)+'；复检凭证或撤下有争议的货品可降低风险。');
      }else if(v.audit)desc(administration,'今天没有定期检查；来路可疑的货仍会占用仓位。');
      desc(administration,'账簿保存在这台设备的当前账户和存档位。返回原当铺，不会结束今天。');
    }
    restoreFocus(focus);
  }
  function restoreFocus(focus){
    if(!focus)return;
    const node=Array.from(shell.querySelectorAll('[data-bp-focus]')).find(n=>n.dataset.bpFocus===focus&&!n.disabled);
    (node??navButtons[pane])?.focus({preventScroll:true});
  }
  function verifyNetwork({action,title,detail,focusKey,anchor}){
    if(disposed||readOnly||shell.querySelector('.bpn-confirm'))return;
    // The existing game Escape listener returns to the original counter; modal Escape only cancels its own prompt.
    const dialog=el(shell,'dialog',null,'bpn-confirm');
    dialog.setAttribute('aria-label',title);
    const content=el(dialog,'div',null,'bpn-confirm-content');
    el(content,'h3',title);
    desc(content,detail);
    const row=el(content,'div',null,'bp-row');
    let submitted=false;
    const cancel=button(row,'取消',()=>dialog.close());
    button(row,'确认',()=>{submitted=true;dialog.close();dialog.remove();perform(action,focusKey);},{primary:true});
    dialog.addEventListener('cancel',e=>{e.preventDefault();dialog.close();});
    dialog.addEventListener('keydown',e=>{if(e.key==='Escape'){e.stopPropagation();e.preventDefault();dialog.close();}});
    dialog.addEventListener('close',()=>{dialog.remove();if(!submitted&&anchor?.isConnected)anchor.focus({preventScroll:true});},{once:true});
    dialog.showModal();
    cancel.focus();
  }
  unmount=()=>{if(disposed)return;disposed=true;stopTabMotion();skinWatch?.disconnect();reduce?.removeEventListener?.('change',stopTabMotion);shell.remove();};
  render();
  heading.focus({preventScroll:true});
  return unmount;
}

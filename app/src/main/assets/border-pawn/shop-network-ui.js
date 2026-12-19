// Only presentation; the shop engine owns permissions, balances and the active ledger.
const list=value=>Array.isArray(value)?value:[];
const showAmount=(value,unit=' 银')=>Number.isFinite(value)?value+unit:'未定';
const displayText=(value,fallback)=>typeof value==='string'&&value.trim()?value:fallback;

export function renderShopNetwork({doc,parent,view,perform,verify,el,button,goCounter}){
  if(!doc||!parent||!view?.network)return;
  const graph=view.network;
  const active=view.phase==='open';
  const shell=el(parent,'div',null,'bp-network');
  const intro=el(shell,'header',null,'bpn-intro');
  el(intro,'p','边境港 · 路线账','bp-kicker');
  el(intro,'h3','从旧柜台走到整座港口');
  el(intro,'p','探路找货，将库存调往分店，或把原料留给跨班工坊。三个地方共用同一本账。','bpn-lede');
  const summary=el(intro,'div',null,'bpn-pills');
  el(summary,'span','外出余 '+showAmount(graph.visitsLeft,' 次'));
  el(summary,'span','调拨余 '+showAmount(graph.shippingLeft,' 次'));
  el(summary,'span','修理件 '+showAmount(view.parts,' 枚'));
  if(!active)el(intro,'p','本班已打烊。可以查看各处情况，下一班再出门、调拨或制作。','bp-muted');
  const titleFor={routes:'港口走货图',branches:'分店柜位',workshop:'隔班工坊'};
  const jump=el(shell,'nav',null,'bpn-jump');
  jump.setAttribute('aria-label','街区经营区域');
  for(const [id,title] of Object.entries(titleFor)){
    const link=el(jump,'a',title);link.href='#bp-network-'+id;
    link.addEventListener('click',e=>{
      const section=doc.getElementById('bp-network-'+id);
      if(!section)return;
      e.preventDefault();section.focus({preventScroll:true});section.scrollIntoView({block:'start'});
    });
  }
  function panel(id,kicker,description){
    const section=el(shell,'section',null,'bpn-section');section.tabIndex=-1;
    section.id='bp-network-'+id;
    const h=el(section,'header',null,'bpn-heading');
    el(h,'p',kicker,'bp-kicker');
    const t=el(h,'h3',titleFor[id]);t.id=section.id+'-title';
    section.setAttribute('aria-labelledby',t.id);
    el(h,'p',description,'bp-muted');
    return section;
  }
  function card(host,name,description,number){
    const box=el(host,'article',null,'bpn-card');
    const h=el(box,'div',null,'bpn-card-head');
    if(number)el(h,'span',number,'bpn-mile').setAttribute('aria-hidden','true');
    el(h,'h4',name);
    if(description)el(box,'p',description,'bp-muted');
    return box;
  }
  function why(host,reason){if(reason)el(host,'p',reason,'bpn-reason');}
  function act(host,{label,title=label,detail,action,focusKey,disabled,confirm=false}){
    let b;
    b=button(host,label,()=>{
      if(disabled)return;
      if(confirm)verify?.({action,title,detail,focusKey,anchor:b});
      else perform?.(action,focusKey);
    },{disabled,focus:focusKey,primary:confirm});
    return b;
  }
  function rows(container,items,format){
    const ul=el(container,'ul',null,'bpn-rows');
    for(const item of items)format(el(ul,'li'),item);
  }
  function restockPanel(box,b){
    const r=b.replenishment;
    if(!r)return;
    const key='network:restock:'+b.id;
    if(r.receipt){
      const receipt=el(box,'p','第 '+r.receipt.day+' 班 · '+r.receipt.line,'bpn-restock-receipt');
      receipt.setAttribute('role','status');
    }
    if(r.plan){
      const plan=el(box,'div',null,'bpn-chart-note bpn-restock-active');
      el(plan,'strong','已登记跨班补货');
      el(plan,'p','「'+r.plan.name+'」 · 少于 '+r.plan.target+' 件时调入','bpn-meta');
      el(plan,'p',r.condition,'bp-muted');
      el(plan,'p','总店仍可手动处理这件货；如货品已变动，开柜时取消计划。','bp-muted');
      act(plan,{label:'取消补货计划',action:{type:'network_restock_cancel',id:b.id},focusKey:key,disabled:!active});
      return;
    }
    const block=el(box,'details',null,'bpn-chart-note bpn-restock');
    const trigger=el(block,'summary','安排跨班补货');
    trigger.dataset.bpFocus=key;
    const content=el(block,'div',null,'bpn-restock-content');
    el(content,'p','只从总店选一件现货；开柜时柜位不足才搬过去。不买货、不卖货、不扣银。','bp-muted');
    if(r.other){el(content,'p','已有一份发往'+r.other+'的计划；办完或取消后即可再安排。','bp-muted');return;}
    const candidates=list(r.candidates);
    if(!active||r.reason){why(content,r.reason||'开柜后可修改计划');return;}
    if(!candidates.length){why(content,'没有符合条件的货：先验清来路、退到总店后架。');return;}
    const choose=(label,items)=>{
      const field=el(content,'label',label,'bpn-restock-picker');
      const select=el(field,'select');
      for(const [value,title] of items)el(select,'option',title).value=value;
      return select;
    };
    const lot=choose('要搬的货',[['','请选择一件'],...candidates.map(x=>[x.id,x.name])]);
    const target=choose('分店少于几件时补货',Array.from({length:b.capacity},(_,i)=>['target-'+(i+1),(i+1)+' 件']));
    const preview=el(content,'p','选好货后可预览，不会立刻移动。','bp-muted');
    preview.setAttribute('role','status');
    const description=chosen=>'「'+chosen.name+'」会在之后第一个低于 '+target.selectedOptions[0].textContent+'的开柜时到'+b.name+'。占用当天一次调拨，不自动出售，不扣营运银。';
    let send;
    send=button(content,'登记补货计划',()=>{
      const chosen=candidates.find(x=>x.id===lot.value);
      if(!chosen||!active)return;
      verify?.({action:{type:'network_restock_set',id:b.id,stockId:chosen.id,targetId:target.value},
        title:'登记发往'+b.name+'的补货计划',detail:description(chosen),focusKey:key,anchor:send});
    },{disabled:true,primary:true});
    function refresh(){
      const chosen=candidates.find(x=>x.id===lot.value);
      send.disabled=!chosen;
      preview.textContent=chosen?description(chosen):'选好货后可预览，不会立刻移动。';
    }
    lot.addEventListener('change',refresh);
    target.addEventListener('change',refresh);
  }
  function staffPanel(box,b){
    const staff=b.staff;
    if(!staff)return;
    const key='network:staff:'+b.id;
    const current=staff.assignment;
    const candidates=list(staff.candidates);
    const targets=list(staff.targets).filter(n=>Number.isSafeInteger(n)&&n>=1&&n<=b.capacity);
    const nameFor=value=>candidates.find(c=>c.id===value)?.label??'已选类别';
    const block=el(box,'details',null,'bpn-chart-note bpn-staff');
    const trigger=el(block,'summary',current?'店员代管 · 已委派':'委派店员补货');
    trigger.dataset.bpFocus=key;
    if(current)el(trigger,'span',nameFor(current.category)+' · 目标 '+current.target+' 件','bpn-staff-rule');
    const content=el(block,'div',null,'bpn-restock-content');
    el(content,'p','每班开柜时，分店同类库存低于目标件数且还有空位，才尝试补一件。只搬总店已验明来路、未上架且未留货的自有货；至少留一件同类货给总店。','bp-muted');
    el(content,'p','指定单件的跨班补货优先；代管共用调拨名额，不买货、不卖货、不扣银。','bp-muted');
    if(active&&!staff.disabled&&!staff.reason&&candidates.length&&targets.length){
      const fields=el(content,'div',null,'bpn-staff-fields');
      const selectFor=(label,values)=>{
        const field=el(fields,'label',label,'bpn-restock-picker'), select=el(field,'select');
        for(const [value,label] of values)el(select,'option',label).value=value;
        return select;
      };
      const category=selectFor('补货类别',[['','请选择类别'],...candidates.map(c=>[c.id,c.label+(Number.isSafeInteger(c.eligible)?' · 可选 '+c.eligible+' 件':'')])]);
      const target=selectFor('分店目标库存',targets.map(n=>['target-'+n,n+' 件']));
      if(current){
        if(candidates.some(c=>c.id===current.category))category.value=current.category;
        if(targets.includes(current.target))target.value='target-'+current.target;
      }
      const preview=el(content,'p',null,'bp-muted');
      preview.setAttribute('role','status');
      const description=()=> '从下一班起，若'+b.name+'的同类库存低于 '+target.selectedOptions[0].textContent+
        '且仍有空位，店员尝试从总店后架补一件「'+nameFor(category.value)+'」。总店至少留一件同类，调拨名额不足就跳过，不买货、不卖货、不扣银。';
      const unchanged=()=>current&&current.category===category.value&&'target-'+current.target===target.value;
      const valid=()=>candidates.some(c=>c.id===category.value)&&!unchanged();
      let set;
      set=button(content,current?'更新代管规则':'确认委派店员',()=>{
        if(!valid()||!active)return;
        verify?.({action:{type:'network_staff_set',id:b.id,stockId:category.value,targetId:target.value},
          title:(current?'更新':'确认')+b.name+'代管规则',detail:description(),focusKey:key,anchor:set});
      },{disabled:true,primary:true});
      const refresh=()=>{
        set.disabled=!valid();
        preview.textContent=category.value?description():'先选类别预览；确认不会立刻移动货物。';
      };
      category.addEventListener('change',refresh);
      target.addEventListener('change',refresh);
      refresh();
    }else why(content,staff.reason||(!active?'下班开柜后可修改规则。':'该分店暂无可指定的类目。'));
    if(current)act(content,{label:'停止店员代管',title:'停止'+b.name+'代管',
      detail:'未来不再按这条规则补货，已经调入的货仍留在分店，也不会取消单件补货计划。',
      action:{type:'network_staff_cancel',id:b.id},focusKey:key,disabled:!active,confirm:true});
    if(staff.status)el(box,'p',staff.status,'bpn-staff-status bp-muted');
    if(staff.receipt?.line){
      const t=Number.isSafeInteger(staff.receipt.day)?'第 '+staff.receipt.day+' 班 · ':'';
      el(box,'p',t+staff.receipt.line,'bpn-restock-receipt').setAttribute('role','status');
    }
  }
  const routePanel=panel('routes','01 · 出门找货','每个地点每日只到访一次。路费只解锁现场商单，不会自动买货；回柜台验货、议价，再决定收不收。');
  const chart=graph.chart;
  if(chart){
    const note=el(routePanel,'div',null,'bpn-chart-note');
    el(note,'strong',chart.open?'外堤图 · 已登记':'外堤新线');
    el(note,'p',chart.open?'水塔、盐路、支轨、栈房已入图。到外堤后先挑货台，再回柜台核价。':'领图后可走四处新的跑货点，也能在更后面的班次开盐路交换棚。领图不花银、不占外出。','bp-muted');
    if(!chart.open){
      act(note,{label:'领取外堤港图',action:{type:'network_chart',id:chart.id},focusKey:'network:chart',disabled:!active||!!chart.reason});
      why(note,chart.reason);
    }else{
      button(note,'打开外堤步行图',()=>{
        const map=parent.querySelector('.bp-port-walk');
        if(map?.getClientRects().length){map.open=true;map.querySelector('summary')?.focus();map.scrollIntoView({block:'start'});}
        else{routePanel.focus({preventScroll:true});routePanel.scrollIntoView({block:'start'});}
      },{focus:'network:chart'}).classList.add('bpn-pixel-only');
    }
  }
  const stops=list(graph.stops);
  const innerGrid=el(routePanel,'div',null,'bpn-route-grid');
  if(!stops.length)el(innerGrid,'p','今天没有可走的路线。','bp-muted');
  let outerGrid;
  if(stops.some(s=>s.charted)){
    el(routePanel,'h4','外堤四站','bpn-route-group');
    outerGrid=el(routePanel,'div',null,'bpn-route-grid bpn-outer-routes');
  }
  for(const [i,stop] of stops.entries()){
    const box=card(stop.charted?outerGrid:innerGrid,stop.name,stop.description,String(i+1).padStart(2,'0'));
    box.id='bp-network-stop-'+stop.id;box.tabIndex=-1;
    const state=stop.visited?'已走过':view.day<stop.day?'第 '+stop.day+' 班开放':'未到访';
    el(box,'p',state+' · 路费 '+showAmount(stop.cost),'bpn-meta');
    const offers=list(stop.offers);
    const choosing=stop.visited&&stop.hasRouteEvent&&!stop.selectedChoice;
    if(choosing){
      const event=el(box,'div',null,'bpn-route-event');
      el(event,'strong','抵达后：选一处货台','bpn-subhead');
      el(event,'p',stop.event,'bp-muted');
      for(const choice of list(stop.choices)){
        const option=el(event,'div',null,'bpn-local-choice');
        el(option,'strong',choice.label);
        el(option,'p',choice.detail,'bp-muted');
        el(option,'p',list(choice.preview).map(p=>p.label).filter(Boolean).join('、'),'bp-muted');
        const disabled=!active||choice.disabled;
        act(option,{label:(choice.cost>0?'付 '+showAmount(choice.cost)+' · ':'免费 · ')+choice.label,
          title:'选择 '+choice.label,detail:'支付 '+showAmount(choice.cost)+' 才能查看该组商单。不会自动买货，本班不能改选。',
          action:{type:'network_route_choice',id:stop.id,choiceId:choice.id},focusKey:'network:pick:'+stop.id,disabled,confirm:choice.cost>0});
        if(disabled)why(option,choice.reason);
      }
    }
    if(stop.selectedChoice)el(box,'p','已选：'+stop.selectedChoice,'bpn-meta');
    if(stop.visited&&offers.length)rows(box,offers,(row,o)=>el(row,'p',displayText(o?.label,'现场商单'),'bp-muted'));
    if(stop.visited&&!choosing&&typeof goCounter==='function')
      button(box,'回柜台查看商单',goCounter,{focus:stop.hasRouteEvent?'network:pick:'+stop.id:'network:visit:'+stop.id});
    else if(!stop.visited){
      const disabled=!active||stop.disabled||graph.visitsLeft===0;
      act(box,{label:'前往'+stop.name,title:'走一趟 '+stop.name,
        detail:'支出 '+showAmount(stop.cost)+'，消耗一次到访。'+(stop.hasRouteEvent?'到站后还需选择货台，不会自动成交。':'抵达后可回柜台验货，不会自动成交。'),
        action:{type:'network_visit',id:stop.id},focusKey:'network:visit:'+stop.id,disabled,confirm:true});
      if(disabled)why(box,stop.reason||(!active?'打烊中':graph.visitsLeft===0?'本班到访次数用完':'暂不可到访'));
    }
  }
  const branchPanel=panel('branches','02 · 同仓周转','同一件货只能在一处。调到分店后，主柜不能再卖它；可撤回或按分店当班报价成交。分店按班计租。');
  const branchGrid=el(branchPanel,'div',null,'bpn-card-grid');
  const branches=list(graph.branches);
  if(!branches.length)el(branchGrid,'p','暂无可开的分店。','bp-muted');
  for(const branch of branches){
    const box=card(branchGrid,branch.name,branch.description);
    const listed=list(branch.listed);
    if(branch.charted)el(box,'p','外堤 · 陆路调拨','bpn-meta');
    const buyer=typeof branch.buyer==='string'?branch.buyer:branch.buyer?.name;
    if(buyer)el(box,'p','收货人：'+buyer,'bp-muted');
    el(box,'p',[branch.open?('货架 '+listed.length+'/'+(branch.capacity??'—')):('开柜 '+showAmount(branch.cost)),('每班租 '+showAmount(branch.rent))].join(' · '),'bpn-meta');
    if(!branch.open){
      const disabled=!active||branch.disabled;
      act(box,{label:(branch.cost===0?'恢复营业：':'开设')+branch.name,title:'开设 '+branch.name,
        detail:(branch.cost===0?'复开不再收开柜费。':'开柜支出 '+showAmount(branch.cost)+'。')+' 营业后每班账单增加 '+showAmount(branch.rent)+'。',
        action:{type:'network_open',id:branch.id},focusKey:'network:open:'+branch.id,disabled,confirm:true});
      if(disabled)why(box,branch.reason||(!active?'打烊中':'第 '+branch.day+' 班开放'));
      continue;
    }
    restockPanel(box,branch);
    staffPanel(box,branch);
    el(box,'strong','分店现货','bpn-subhead');
    if(!listed.length)el(box,'p','货架暂空','bp-muted');
    else rows(box,listed,(row,lot)=>{
      el(row,'p',lot.name,'bpn-lot-name');
      el(row,'p',Number.isFinite(lot.offer)?'收购价 '+showAmount(lot.offer):'暂未出价','bp-muted');
      const actions=el(row,'div',null,'bpn-actions');
      act(actions,{label:'在此成交',title:'卖出 '+lot.name,
        detail:'本店按 '+showAmount(lot.offer)+' 成交；卖出后从共有库存移除这件货。',
        action:{type:'network_sale',id:branch.id,stockId:lot.id,quoteRev:view.revision},
        focusKey:'network:sale:'+branch.id+':'+lot.id,disabled:!active||!lot.canSell||!Number.isFinite(lot.offer),confirm:true});
      act(actions,{label:'撤回总店',action:{type:'network_return',id:branch.id,stockId:lot.id},
        focusKey:'network:return:'+branch.id+':'+lot.id,disabled:!active||lot.canReturn===false});
      for(const to of list(lot.relays)){
        act(actions,{label:'直送'+to.name+' · '+showAmount(to.fee),title:'直送 '+lot.name,
          detail:'从'+branch.name+'直送'+to.name+'，运费 '+showAmount(to.fee)+'，占一个调拨名额；下一班到店。按当前行情参考收购价 '+showAmount(to.estimate)+'，到站再决定是否卖出。',
          action:{type:'network_relay',id:branch.id,stockId:lot.id,targetId:to.id},focusKey:'network:relay:'+branch.id+':'+lot.id+':'+to.id,
          disabled:!active||to.disabled,confirm:true});
        if(to.disabled)why(row,to.reason);
      }
      if(!lot.canSell)why(row,lot.reason);
      if(lot.canReturn===false)why(row,lot.returnReason);
    });
    el(box,'strong','可从总店调入','bpn-subhead');
    const stock=list(branch.available);
    if(!stock.length)el(box,'p','总店没有可调拨的现货。','bp-muted');
    else rows(box,stock,(row,lot)=>{
      el(row,'p',lot.name,'bpn-lot-name');
      const disabled=!active||lot.disabled||graph.shippingLeft===0;
      act(row,{label:'调拨到此柜',action:{type:'network_send',id:branch.id,stockId:lot.id},
        focusKey:'network:send:'+branch.id+':'+lot.id,disabled});
      if(disabled)why(row,lot.reason||(graph.shippingLeft===0?'本班调拨次数用完':null));
    });
    if(branch.canPause===true){
      act(box,{label:'暂停营业',title:'暂停 '+branch.name,
        detail:'本班租金仍会结算，开柜费不退。之后复开不再收开柜费。'+(branch.replenishment?.plan?'该分店的补货计划会同时取消。':''),
        action:{type:'network_pause',id:branch.id},focusKey:'network:pause:'+branch.id,disabled:!active,confirm:true});
    }

  }
  const workPanel=panel('workshop','03 · 原料变成成品','按配方选择实物，提交后锁定原料并登记成本。翻到下一班才交货；成品还可以再加工。');
  if(graph.queue||graph.finished){
    const receipt=el(workPanel,'p',null,'bpn-queue');
    receipt.setAttribute('role','status');
    receipt.textContent=graph.queue?('在制：'+graph.queue.name+' · 第 '+graph.queue.due+' 班可交'):'最近完工：'+graph.finished.name;
  }
  const recipeGrid=el(workPanel,'div',null,'bpn-card-grid');
  const recipes=list(graph.recipes);
  if(!recipes.length)el(recipeGrid,'p','当前没有工坊配方。','bp-muted');
  for(const recipe of recipes){
    const box=card(recipeGrid,recipe.name,recipe.description);
    const inputs=list(recipe.inputs);
    const material=el(box,'div',null,'bpn-recipe-math');
    el(material,'span',inputs.map(x=>x.name??x.id).join(' ＋ ')||'备料中');
    el(material,'span','→','bpn-arrow').setAttribute('aria-hidden','true');
    el(material,'strong',recipe.outputName);
    el(box,'p','加工费 '+showAmount(recipe.cost)+' · 修理件 '+showAmount(recipe.parts,' 枚'),'bpn-meta');
    if(recipe.disabled||!active){
      why(box,recipe.reason||(!active?'打烊中':view.day<recipe.day?'第 '+recipe.day+' 班开放':'暂不可开工'));
      continue;
    }
    const choices=list(recipe.choices);
    if(!choices.length)el(box,'p','总店还没备齐这份配方的现货。','bp-muted');
    else rows(box,choices,(row,choice)=>{
      const lotIds=list(choice.stockIds);
      const names=list(choice.names).filter(x=>typeof x==='string').join(' ＋ ');
      if(names)el(row,'p',names,'bpn-lot-name');
      act(row,{label:choices.length===1?'提交配方':'用这批原料',title:'开工 '+recipe.name,
        detail:(names?('投入 '+names+'。'):'')+'支出 '+showAmount(recipe.cost)+' 和 '+showAmount(recipe.parts,' 枚修理件')+'，下一班得到 '+recipe.outputName+'。',
        action:{type:'network_make',id:recipe.id,lotIds},focusKey:'network:make:'+recipe.id+':'+lotIds.join('|'),
        disabled:choice.disabled||!lotIds.length,confirm:true});
      if(choice.disabled)why(row,choice.reason);
    });
  }
  return shell;
}

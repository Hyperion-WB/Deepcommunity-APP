export function renderShopRoute({area,route,el,panel,desc,button,options,go}){
  const grid=el(area,'div',null,'bp-panels');
  const left=el(grid,'div',null,'bp-stack'),right=el(grid,'div',null,'bp-stack');
  const chosen=route.active;
  if(!chosen){
    const select=panel(left,'每本账一条专线','你靠什么养活这间店？');
    desc(select,'选定以后，路线供货、加工和买家会不同。普通买卖、旧库存、港口和原有事业仍能照常使用。经营路线不能在同一本账更换。');
    for(const p of route.profiles){
      const card=el(select,'article',null,'bp-line');
      el(card,'p',p.kicker,'bp-kicker');el(card,'h4',p.title);desc(card,p.summary);options(card,[p.action]);
    }
    const info=panel(right,'想换口味，再开一份账','可以随时打烊再回来');
    desc(info,'同一账簿只能选一次；先留着原来的账，换个存档槽可以体验另一条路线。没有现实计时、没有菜园金币消耗。');
    return;
  }
  const workshop=panel(left,chosen.kicker,chosen.title);
  desc(workshop,chosen.summary);
  const row=el(workshop,'div',null,'bp-row');
  button(row,'去柜台找专供',()=>go('counter'),{primary:true,focus:'route-counter'});
  button(row,'去货架验件／陈列',()=>go('stock'),{focus:'route-stock'});
  el(workshop,'p','本班交货 '+route.used+' / '+route.limit+' · 累计 '+route.total+' 笔','bp-chip');
  if(chosen.machine){
    const box=el(workshop,'div',null,'bp-line');el(box,'h4',chosen.machine);
    el(box,'p','余电 '+route.power+' / '+route.maxPower+' · 每开一班恢复两格','bp-chip');
    if(route.queue)desc(box,'在制：'+route.queue.name+' · 第 '+route.queue.due+' 班开柜完工。');
    if(route.finished)desc(box,'这班完工：'+route.finished.name+'，可选下面的专门买主。');
    options(box,route.powerActions);
  }
  const lots=panel(left,'先看成本，再决定去向','路线货签');
  if(!route.lots.length)desc(lots,'暂时没有能沿这条路线办理的货。柜台供货单标有「'+chosen.title+'」。');
  for(const item of route.lots){
    const card=el(lots,'article',null,'bp-line');el(card,'h4',item.name);
    desc(card,item.note);
    options(card,item.actions);
  }
  const receipts=panel(right,'同一间店，不同的账法','路线营业簿');
  el(receipts,'p','路线交货实收累计 '+route.earnings+' 银（未扣进货与加工）','bp-chip');
  options(receipts,route.deskActions);
  if(!route.notes.length)desc(receipts,'这里会记录路线工序、交货和设备升级。');
  for(const note of [...route.notes].reverse()){
    const card=el(receipts,'article',null,'bp-line');el(card,'p','第 '+note.day+' 班','bp-kicker');desc(card,note.line);
  }
}

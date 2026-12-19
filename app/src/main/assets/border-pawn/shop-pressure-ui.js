// Present the engine's options without inferring outcomes or spending on render.
const list=value=>Array.isArray(value)?value:[];
const text=value=>typeof value==='string'?value:'';
const signed=value=>(value>=0?'+':'')+value;

function cashLine(option){
  if(option.type==='pressure_resolve'&&option.cost==null)return '本班无需付银';
  if(!Number.isSafeInteger(option.cost)||option.cost<0)return '';
  if(option.cost===0)return '本班无需付银';
  return '本班支出 '+option.cost+' 银';
}

function effectsFor(option){
  const facts=list(option.effects)
    .filter(fact=>text(fact?.label)&&text(fact?.value));
  const cost=cashLine(option);
  if(cost&&!facts.some(x=>x.label==='现金'))facts.unshift({label:'现金',value:cost});
  if(Number.isSafeInteger(option.reward)&&option.reward>0&&!facts.some(x=>x.label==='收入'))
    facts.push({label:'收入',value:'本班 '+signed(option.reward)+' 银'});
  return facts;
}

export function renderShopPressure({parent,pressure,view,mode='counter',el,button,perform,verify,goCounter,readOnly=false}){
  if(!pressure)return null;
  const event=pressure.event;
  const waiting=Boolean(event&&!event.resolved&&list(event.options).length);
  const notices=list(pressure.notices);
  const starts=list(pressure.actions);
  if(mode==='books'&&!pressure.active)return null;
  const section=el(parent,'section',null,'bpp-panel');
  section.setAttribute('aria-label','街区变数');

  if(mode==='books'){
    el(section,'h4','街区变数的回执');
    if(waiting&&typeof goCounter==='function'){
      el(section,'p','待处理：'+text(event.title),'bpp-state');
      button(section,'去柜台处理',goCounter,{focus:'pressure:go'});
    }
    if(!notices.length)el(section,'p','尚无街区变数回执。','bp-muted');
    else{
      const journal=el(section,'ol',null,'bpp-log');
      for(const receipt of notices.slice(-6).reverse()){
        const line=el(journal,'li');
        if(Number.isSafeInteger(receipt?.day))el(line,'strong','第 '+receipt.day+' 班');
        el(line,'span',text(receipt?.line)||text(receipt?.detail));
      }
    }
    return section;
  }

  const addChoices=(where,raw)=>{
    const choices=el(where,'div',null,'bpp-choices');
    for(const option of list(raw)){
      if(!['pressure_start','pressure_resolve'].includes(option?.type)||!text(option.id)||!text(option.label))continue;
      const {type,id,choiceId}=option;
      const action=type==='pressure_start'?{type,id}:{type,id,choiceId};
      const focusKey='pressure:heading';
      const optionKey='pressure:'+type+':'+id+':'+(text(choiceId)||'');
      const article=el(choices,'article',null,'bpp-choice');
      const effects=effectsFor(option);
      el(article,'h4',option.label);
      if(effects.length){
        const facts=el(article,'dl',null,'bpp-effects');
        for(const item of effects){
          const row=el(facts,'div');
          el(row,'dt',item.label);
          el(row,'dd',item.value);
        }
      }
      if(text(option.detail))el(article,'p',option.detail,'bp-muted');
      const blocked=readOnly||option.disabled===true||(type==='pressure_resolve'&&!text(choiceId));
      const reason=readOnly?'此账簿当前只可查看。':text(option.reason);
      if(reason)el(article,'p',reason,'bpp-reason');
      let anchor;
      anchor=button(article,type==='pressure_start'?'查看开启条件':option.label,()=>{
        if(blocked)return;
        if(type==='pressure_start'||option.confirm===true||option.cost>0){
          if(typeof verify!=='function')return;
          const summary=[text(option.detail),...effects.map(x=>x.value)].filter(Boolean).join('；');
          verify({action,title:option.label,detail:summary,focusKey,anchor});
        }else if(typeof perform==='function')perform(action,focusKey);
      },{disabled:blocked,focus:optionKey});
    }
  };
  if(!pressure.active){
    if(!starts.length)return section;
    const disclosure=el(section,'details',null,'bpp-disclosure');
    el(disclosure,'summary','港区变局 · 可选挑战');
    const content=el(disclosure,'div',null,'bpp-detail');
    el(content,'p',text(pressure.intro)||'按账簿主动开启；原有货物和进度不会被重置。','bp-muted');
    addChoices(content,starts);
    return section;
  }

  const labels=el(section,'div',null,'bpp-kicker');
  el(labels,'span','街区变数');
  el(labels,'span',event?.resolved?'本班已处理':waiting?'本班待处理':event?'本班已打烊':'已启用','bpp-label');
  const heading=el(section,'h4',event?.title||'本班没有待处理的变数');
  heading.tabIndex=-1;
  heading.dataset.bpFocus='pressure:heading';
  if(event&&!event.resolved){
    const currentCash=Number.isSafeInteger(view?.cash)?'手头 '+view.cash+' 银':'';
    const due=Number.isSafeInteger(event.due)?'第 '+event.due+' 班截止':'';
    if(currentCash||due)el(section,'p',[currentCash,due].filter(Boolean).join(' · '),'bpp-state');
    if(text(event.detail))el(section,'p',event.detail,'bp-muted');
    if(waiting)addChoices(section,event.options);
  }else{
    const latest=notices.at(-1);
    if(latest?.line){
      el(section,'p',(Number.isSafeInteger(latest.day)?'上次 · 第 '+latest.day+' 班：':'上次：')+latest.line,'bpp-receipt');
    }else if(text(pressure.intro))el(section,'p',pressure.intro,'bp-muted');
    if(text(pressure.forecast))el(section,'p',pressure.forecast,'bp-muted');
  }
  return section;
}

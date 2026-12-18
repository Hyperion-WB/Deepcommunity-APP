import {NIGHT_CATALOG as catalog} from "./night-catalog.js";
import {NIGHT_CHAPTERS_A} from "./night-chapters-a.js";
import {NIGHT_CHAPTERS_B,NIGHT_WEEKS} from "./night-chapters-b.js";
import {NIGHT_WARES} from "./night-wares.js";
import {createNightGame,restoreNightGame,performNightAction,getNightView,nightWeekKey,listNightWeeks,nightSaveKey,receiptText} from "./night-season.js";

const roamArtIndex=new Map([
  "night-tea-break-seal","night-praise-drops","night-blue-weather-charm","night-canteen-pair-bowl","night-bad-advice-tongue","night-tame-silence-tab","night-soft-idle-rest","night-paw-stamp-clay","night-round-cat-pad","night-notice-pennant","night-unready-question-card","night-excavator-model-hat",
  "night-backup-spatula","night-complaints-funnel","night-two-chair-audio","night-practice-stripe-medal","night-not-hot-fan","night-corner-peen","night-rural-ceramic-tumbler","night-so-be-it-fan","night-quiet-sachet-casing","night-small-result-scroll","night-gentle-spotlight-sash","night-two-seat-coupon",
  "night-back-off-prop","night-drawl-whistle","night-lucky-cloth-envelope","night-bamboo-silence-block","night-gentle-rant-mask","night-windbreaker-streamer","night-no-title-lanyard","night-slow-clock-gear","night-cobbled-dino","night-rentable-cape","night-vegetable-wicker-hamper","night-savory-coffee-saucer",
  "night-perplexed-metal-fish","night-day-trip-harness","night-small-lens-oracle","night-uncombed-stage-wig","night-whistle-frog-figurine","night-crawl-frog-cart","night-kneaded-whisker-ball","night-returning-grass-brim","night-shark-cart-rider","night-shell-buddy-blanket","night-melon-sliver-dialogue","night-stage-stone-mallet",
  "night-lantern-score","night-far-door-boots","night-same-start-medal","night-glare-ring-dummy","night-second-check-jade","night-ridge-clerk-mask","night-tripod-kiln-charm","night-reconciled-tin-cup","night-alpine-wattle-duck","night-old-dynasty-ledger-token","night-rule-switch-grid","night-woven-loom-pendant",
  "night-puddle-frog-tableau","night-porch-signal-lens","night-workshop-strap-apron","night-training-rebound-ball","night-cream-lizard-rag","night-yellow-corner-flower","night-shade-night-glasses",
].map((id,i)=>[id,i]));
const FIRST_WEEK="2026-12-14";
const nameOf={story:"五章长线",roam:"偶遇来客",weekly:"本周同案",archives:"旧案档案"};
const money=n=>Number.isFinite(n)?String(n):"—";

export function drawNight({root,key,slot,view,focus,repaint}){
  const add=(where,tag,txt,cls)=>{const el=document.createElement(tag);if(txt)el.textContent=txt;if(cls)el.className=cls;where.append(el);return el;};
  const btn=(where,txt,click,{id,disabled=false,pressed,primary=false}={})=>{
    const b=add(where,"button",txt,primary?"night-primary":"secondary");
    b.type="button";b.disabled=!!disabled;b.onclick=click;
    if(id)b.dataset.nightFocus=id;
    if(pressed!=null)b.setAttribute("aria-pressed",String(pressed));
    return b;
  };
  const shell=add(root,"div",null,"night-panel");
  const banner=add(shell,"section",null,"night-banner");
  add(banner,"p","夜值新簿  /  五章","micro");
  add(banner,"h3","两张单，一件货");
  add(banner,"p","每班都有自己的证词、流转单和买家。换柜台不结账，随时接着玩。");
  const status=add(shell,"p",view.message??"","night-live");
  status.setAttribute("role","status");
  const nav=add(shell,"nav",null,"night-nav");
  nav.setAttribute("aria-label","夜值新簿玩法");
  view.mode??="story";
  const currentWeek=nightWeekKey(Date.now());
  for(const [mode,label] of Object.entries(nameOf))btn(nav,label,()=>{
    Object.assign(view,{mode,week:mode==="weekly"?currentWeek:null,message:""});repaint("tab-"+mode);
  },{id:"tab-"+mode,pressed:view.mode===mode&&(mode!=="weekly"||view.week===currentWeek)});
  if(view.mode==="archives"){
    add(shell,"p","过去的题可以补玩；每周用同样的起始资金，互不影响。","night-note");
    const ws=listNightWeeks(catalog,Date.now(),52).filter(w=>(w.key??w.weekKey)>=FIRST_WEEK&&(w.key??w.weekKey)<currentWeek);
    if(!ws.length)add(shell,"p","首周正在进行，结周后这份同案会归档。","night-note");
    for(const w of ws){
      const wk=w.key??w.weekKey;
      if(!wk||wk===currentWeek)continue;
      const action=add(shell,"section",null,"night-card");
      add(action,"h4",(w.title??"同案")+" · "+wk);
      btn(action,"打开这份旧案",()=>{Object.assign(view,{mode:"weekly",week:wk,message:""});repaint("tab-weekly");});
    }
  }else{
    try{
      if(view.mode==="weekly")view.week??=currentWeek;
      const ns=key+":night:"+(slot+1)+":";
      const seedKey=ns+"seed";
      let seed=sessionSeed(seedKey);
      const blank=createNightGame(catalog,{mode:view.mode,seed,weekKey:view.week??undefined});
      const storageKey=ns+nightSaveKey(blank);
      const restore=()=>{
        let raw=null;
        try{raw=localStorage.getItem(storageKey);}catch{}
        if(!raw)return blank;
        const restored=restoreNightGame(raw,catalog,{mode:view.mode,seed,weekKey:view.week??undefined});
        return restored?.state??restored??blank;
      };
      const state=restore(), data=getNightView(state,catalog);
      const stats=add(shell,"p",money(data.cash)+" 营运银 · "+money(data.parts)+" 修理件 · 这本账和原当铺、菜园金币分开","night-stats");
      stats.dataset.nightFocus="night-stats";stats.tabIndex=-1;
      if(data.weekly){
        add(shell,"p","同案期："+(data.weekly.key??view.week)+" · 所有人同货、同预算，结案可自愿分享。","night-note");
      }else if(data.chapter){
        add(shell,"p",typeof data.chapter==="string"?data.chapter:(data.chapter.title??"")+" · "+(data.chapter.brief??""),"night-note");
      }
      if(data.restoreWarning)add(shell,"p",data.restoreWarning,"night-note");
      if(data.errors?.length){add(shell,"p","这份目录还不能开柜："+data.errors[0],"night-note");return;}
      const current=data.scene??null;
      const result=data.result;
      if(current){
        const card=add(shell,"section",null,"night-card night-encounter");
        const copy=add(card,"div");
        const sprite=add(card,"div",null,"night-art");
        paint(sprite,current);
        add(copy,"span",(current.seller??"来客")+" · 第 "+(data.index+1)+" 笔 / "+data.total,"micro");
        add(copy,"h4",current.item?.name??current.title);
        add(copy,"p",current.opening);
        if(current.item?.condition)add(copy,"p",current.item.condition,"night-note");
        if(Number.isFinite(data.price))add(copy,"p","当前要价 "+money(data.price)+(data.estimate?" · 试探报价 "+money(data.estimate.low)+"–"+money(data.estimate.high):""),"night-stats");
        if(Array.isArray(data.inspected)&&data.inspected.length){
          const list=add(copy,"ul",null,"night-evidence");
          for(const clue of current.clues??[])if(data.inspected.some(i=>i===clue.id||i?.id===clue.id))add(list,"li",clue.label+"："+clue.detail);
        }
      }
      if(result){
        const box=add(shell,"section",null,"night-card night-result");
        add(box,"h4",result.title??"柜台回执");
        add(box,"p",typeof result==="string"?result:(result.story??result.message??result.ending??result.detail??"这笔交易已记在账簿里。"));
        if(view.mode==="weekly"){
          const receipt=receiptText(state);
          if(receipt){
            const share=add(box,"textarea",null,"stall-slip");share.readOnly=true;share.rows=3;
            share.value=receipt;share.setAttribute("aria-label","不剧透的同案回执");
            btn(box,"复制同案回执",async()=>{
              try{
                await navigator.clipboard.writeText(receipt);status.textContent="已复制。不会自动发布。";
              }catch{share.focus();share.select();status.textContent="已选中，长按或手动复制。";}
            });
          }
        }
      }
      const opts=add(shell,"div",null,"night-options");
      const perform=(action,nextFocus)=>{
        const out=performNightAction(restore(),catalog,action);
        if(!out?.ok){status.textContent=out?.message??"当前不能选这一步。";return;}
        try{localStorage.setItem(storageKey,JSON.stringify(out.state));}
        catch{status.textContent="设备存储不可用，这笔没有记账。";return;}
        view.message=out.message??"已记在夜值账簿。";repaint(nextFocus??"night-stats");
      };
      const optionRow=(where,o,i)=>{
        const dest=add(where,"section",null,"night-option");
        if(o.type==="offer"){
          const form=add(dest,"form");
          const label=add(form,"label",o.label??"自填报价");
          const input=add(label,"input");input.type="number";input.min="1";input.inputMode="numeric";
          input.max=String(Math.max(1,Number(o.max??(data.price||current?.item?.ask||2)-1)));
          input.value=String(Math.min(Number(input.max),Math.max(1,Number(data.estimate?.low||1))));
          input.required=true;input.disabled=!!o.disabled;
          const submit=btn(form,"出价",()=>{}, {disabled:o.disabled});submit.type="submit";
          form.onsubmit=e=>{e.preventDefault();perform({type:"offer",amount:input.valueAsNumber});};
        }else{
          const label=(o.label??o.type)+
            (Number.isFinite(o.cost)?" · 付 "+o.cost+" 银":Number.isFinite(o.proceeds)?" · 收 "+o.proceeds+" 银":
              Number.isFinite(o.costParts)?" · "+o.costParts+" 零件":"") ;
          const id="option-"+i;
          btn(dest,label,()=>perform({type:o.type,...(o.id===undefined?{}:{id:o.id}),...(o.sceneId===undefined?{}:{sceneId:o.sceneId})},o.type==="inspect"?id:o.sceneId?"stock-heading":null),
              {id,disabled:o.disabled,primary:["next","buy"].includes(o.type)});
        }
        const hint=[o.reason,o.type==="repair"&&Number.isFinite(o.delta)?"普通转卖价 "+(o.delta>0?"+":"")+o.delta+" 银":null,o.type==="repair"?"有买家只收原样，修好前先看清买家条件。":o.detail].filter(x=>typeof x==="string"&&x).join(" · ");
        if(hint)add(dest,"small",hint,"night-note");
      };
      for(const [i,o] of (data.options??[]).entries())optionRow(opts,o,i);
      if(!current&&!result)add(shell,"p","这份账已经结清。可切换玩法，或回看下面的交易记录。","night-note");
      const stock=data.inventory??[];
      if(Array.isArray(stock)&&stock.length){
        const section=add(shell,"details",null,"night-card");
        const label=add(section,"summary","封存货单 · "+stock.length+" 件");label.dataset.nightFocus="stock-heading";
        section.open=focus==="stock-heading";
        for(const row of stock){
          add(section,"p",row.name??row.item?.name??row.sceneId??"封存物件");
          if(row.options?.length){const choices=add(section,"div",null,"night-options");for(const [i,o] of row.options.entries())optionRow(choices,o,row.sceneId+"-"+i);}
        }
      }
      const log=data.archive??[];
      if(Array.isArray(log)&&log.length){
        const history=add(shell,"details",null,"night-card");
        add(history,"summary","夜值流水 · "+log.length+" 条");
        for(const row of log.slice(-24).reverse())add(history,"p",[row.title??row.item??row.sceneId,row.story??row.message??row.ending??row.text].filter(x=>typeof x==="string").join(" · "));
      }
    }catch{
      status.textContent="夜值账簿暂时打不开；原有的主线、寄卖和杂货摊不受影响。";
    }
  }
  if(focus){
    const controls=[...shell.querySelectorAll("[data-night-focus]")];
    (controls.find(b=>b.dataset.nightFocus===focus&&!b.disabled)??controls.find(x=>x.dataset.nightFocus==="night-stats"))?.focus({preventScroll:true});
  }
}
const memorySeeds=new Map();
function sessionSeed(key){
  if(memorySeeds.has(key))return memorySeeds.get(key);
  let seed;
  try{
    seed=localStorage.getItem(key);
    if(!seed){seed=Math.random().toString(36).slice(2,10);localStorage.setItem(key,seed);}
  }catch{seed="seventh-street";}
  memorySeeds.set(key,seed);return seed;
}
function paint(el,scene){
  const item=scene?.item;
  if(!item)return;
  el.setAttribute("role","img");el.setAttribute("aria-label",item.name??"道具");
  const index=roamArtIndex.get(scene.id);
  if(Number.isInteger(index)){
    const cell=index%12;
    el.dataset.atlas=String(Math.floor(index/12)+1);
    el.style.setProperty("--nx",cell%4*100/3+"%");
    el.style.setProperty("--ny",Math.floor(cell/4)*50+"%");
    return;
  }
  const samples=[/乌云|风|雨/,/话筒|麦克风|喇叭|呼叫|耳机|留声|铃/,/橡皮|贴纸|牌|印章|纸|书签/,/胸针|徽|绶带/,/邮箱|邮筒|罐头/,/存钱罐|玩偶|抱枕/,/干饭|碗|杯|锅铲/,/符|卷轴|玉|香囊/,/木鱼|锤/,/奶蛙|苏打/,/表|钟|计时|齿轮/,/柜|箱|盾|背包/];
  let cell=samples.findIndex(re=>re.test(item.name??""));
  if(cell<0)cell=11;
  el.style.setProperty("--nx",cell%4*100/3+"%");
  el.style.setProperty("--ny",Math.floor(cell/4)*50+"%");
  if(/篮球|背带裤/.test(item.name??""))el.classList.add("night-ball");
}

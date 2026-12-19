import {SEQUEL_CHAPTERS} from './shop-sequel-content.js';
// Set this version forward or explicitly migrate old sequel journal entries when price or choice formulas change.
export const SEQUEL_VERSION=1;
export const SEQUEL_KEYS=Object.freeze({sequel_start:['id'],sequel_choose:['id']});
const own=(obj,key)=>Object.hasOwn(obj,key);
const id=k=>'stock-'+k;
const cashLabel=x=>x+' 银';
const offset=s=>s.sequel?s.day-s.sequel.start:-1;
const chapterNumber=n=>n+19;
const chapterSlug=n=>'sequel-'+chapterNumber(n);
const limit=96;
const read=(s,n)=>s?.sequel?.choices?.[n]??null;
const chapterAt=s=>SEQUEL_CHAPTERS[offset(s)]??null;
const active=s=>s.phase==='open';
export function sequelErrors(items){
  const map=new Set(items.map(i=>i.id)), errors=[];
  if(SEQUEL_CHAPTERS.length!==18)errors.push('续章必须有 18 个编写班次');
  const titles=SEQUEL_CHAPTERS.map(c=>c.title);
  if(new Set(titles).size!==titles.length)errors.push('续章标题重复');
  for(const c of SEQUEL_CHAPTERS){
    const across=[...c.offers.map(o=>o.item),...c.customers.map(o=>o.item),...c.decision.flatMap(d=>[d.need,d.supply?.item])].filter(Boolean);
    if(across.some(k=>!map.has(id(k))))errors.push('续章引用未登记货物：'+c.title);
    if(c.offers.some(o=>!Number.isSafeInteger(o.ask)||o.ask<1))errors.push('续章报价无效：'+c.title);
    if(!c.title||!c.brief||c.decision.length<2||new Set(c.decision.map(d=>d.id)).size!==c.decision.length)errors.push('续章叙事无效：'+c.title);
  }
  return errors;
}
const realTradeOn=(s,i)=>s.sequel?.trades.find(t=>t.index===i);
const clearLot=(s,key)=>s.stock.find(l=>l.itemId===id(key)&&!l.branchId&&!l.inWorkshop&&!l.sealed&&!l.listed&&!l.repaired&&l.known==='clear');
const labels={locals:'街坊',guild:'商会',outpost:'档案站'};
function supportTag(s,d,c){
  if(d.need&&!clearLot(s,d.need)){
    const spec=c.items.find(i=>i.id===id(d.need));
    return '请在主店后架保留一件来路核清、未修整的「'+(spec?.name??'旧物')+'」';
  }
  if(d.cash<0&&s.cash<-d.cash)return '现银不足 '+cashLabel(-d.cash);
  if(d.parts<0&&s.parts<-d.parts)return '修理件不足';
  return null;
}
function toOffer(o,k,mark){
  return {id:chapterSlug(k)+'-'+mark,itemId:id(o.item),ask:o.ask,supplier:o.supplier,
    note:mark==='extra'?'来自你本班处理的备选货单；不自动付款。':'故事内真实报价，按原有柜台鉴定与购买。'};
}
function toBuyer(o,k,mark){
  return {id:chapterSlug(k)+'-'+mark,name:o.name,wants:[id(o.item)],budget:o.budget,faction:o.faction,
    requiresEvidence:'clear',preserve:!!o.preserve,note:o.invite?'来自前一班成交留下的介绍信。本班只收一件。':'续章来客。查清来路可正常议价。'};
}
export function sequelShift(s){
  const c=chapterAt(s);
  if(!c)return null;
  const i=offset(s), selected=read(s,i), previous=realTradeOn(s,i-1);
  const chosen=selected&&c.decision.find(d=>d.id===selected.id);
  const offers=c.offers.map((o,n)=>toOffer(o,i,'offer'+(n+1)));
  if(chosen?.supply)offers.push(toOffer(chosen.supply,i,'extra'));
  const customers=c.customers.map((b,n)=>toBuyer(b,i,'buyer'+(n+1)));
  if(previous){
    const regular=c.customers[0];
    customers.push(toBuyer({...regular,invite:true,name:labels[previous.faction]+'介绍客 · 延约',
      budget:Math.min(200,Math.max(regular.budget+12,previous.amount+42))},i,'followup-buyer'));
  }
  return {id:chapterSlug(i),title:chapterNumber(i)+' · '+c.title,brief:c.brief,rent:c.rent,demand:c.demand,
    offers,customers,audit:c.audit};
}
export function sequelFollowups(s,data){
  if(!chapterAt(s))return [];
  const i=offset(s), previous=realTradeOn(s,i-1), earlier=read(s,i-1), out=[];
  if(i===0){
    const sold=[...s.history].reverse().find(r=>r.outcome==='sold');
    if(sold){
      const nm=data.items.find(x=>x.id===sold.itemId)?.name??'旧物';
      out.push('开新账前的回执没有撕掉：第 '+sold.day+' 班售出「'+nm+'」，实收 '+cashLabel(sold.amount)+'。');
    }
    if(s.stock.length)out.push('旧库存原样留在货架；它仍可用于这一轮的供货、选择或展示。');
  }
  if(earlier){
    if(earlier.held){
      const still=s.stock.some(l=>l.id===earlier.held);
      out.push(still?earlier.callback:'先前登记暂留的货后来已不在本铺，保全记录照旧，但此班不再保留现场实物。');
    }else if(earlier.callback)out.push(earlier.callback);
  }else if(i>0)out.push('上一班未选择协作，账上不会补挂费用；普通买卖照常营业。');
  if(previous){
    const nm=data.items.find(x=>x.id===previous.itemId)?.name??'旧物';
    out.push('上班「'+nm+'」的 '+cashLabel(previous.amount)+' 成交留了印记，'+labels[previous.faction]+'介绍了一位额外买家。');
  }
  return out;
}
export function rememberSequelSale(s,{buyer,item,amount}){
  if(!chapterAt(s)||!buyer||!item||!Number.isSafeInteger(amount)||amount<1)return {};
  const index=offset(s);
  const expected='d'+s.day+'-'+chapterSlug(index)+'-';
  if(!buyer.id.startsWith(expected)||realTradeOn(s,index))return {};
  return {sequel:{...s.sequel,trades:[{index,itemId:item.id,amount,faction:buyer.faction,day:s.day},...s.sequel.trades].slice(0,SEQUEL_CHAPTERS.length)}};
}
const unavailable=(s)=>
  s.sequel?'续章已登记':s.day<18?'第 18 班后开放':s.day>=limit?'班次已到尽头':null;
export function applySequel({state:s,data,action:a,act,track,reject}){
  function add(message,patch,economics={}){return track(s,data,act,message,patch,economics);}
  if(a.type==='sequel_start'){
    const blocked=unavailable(s);
    if(a.id!=='ledger'||blocked)return reject(s,blocked??'找不到新经营册。');
    return add('续章已登记，第 '+(s.day+1)+' 班翻到新卷。今日已知报价保持不变。',{
      sequel:{start:s.day+1,choices:{},trades:[],receipts:[]},
    });
  }
  if(a.type!=='sequel_choose'||!active(s))return reject(s,'只能在续章营业时选择一份协作方案');
  const i=offset(s),c=chapterAt(s);
  if(!c||read(s,i))return reject(s,'今日未开放或这一班的协作已敲定');
  const d=c.decision.find(o=>o.id===a.id);
  if(!d)return reject(s,'这份协作单不是本班的');
  const reason=supportTag(s,d,data);
  if(reason)return reject(s,reason);
  const lot=d.need?clearLot(s,d.need):null, positive=Math.max(0,d.cash), spend=-Math.min(0,d.cash);
  const message=d.title+(d.consume?'；物件已离库。':d.need?'；原件仍由你保管。':'。')+(positive?'入账 '+cashLabel(positive)+'。':spend?'支出 '+cashLabel(spend)+'。':'');
  const updated={id:d.id,day:s.day,callback:d.callback,held:lot&&!d.consume?lot.id:null};
  const stock=d.consume?s.stock.filter(l=>l!==lot):s.stock;
  const [fac,inc]=d.rep??[];
  const receipts=[{day:s.day,chapter:chapterNumber(i),message},...s.sequel.receipts].slice(0,18);
  const history=d.consume?[...s.history,{day:s.day,itemId:lot.itemId,stockId:lot.id,outcome:'returned',amount:positive}].slice(-144):s.history;
  return add(message,{
    cash:Math.min(100_000,s.cash+d.cash),parts:Math.min(20,s.parts+d.parts),
    reputation:fac?{...s.reputation,[fac]:Math.min(30,(s.reputation[fac]??0)+inc)}:s.reputation,stock,history,
    sequel:{...s.sequel,choices:{...s.sequel.choices,[i]:updated},receipts},
  },{revenue:positive,expenses:spend,trades:d.consume?1:0});
}
export function sequelView(s,data){
  const i=offset(s), c=chapterAt(s), selected=read(s,i), pending=s.sequel&&s.day<s.sequel.start, blocked=unavailable(s);
  const available=!!c&&active(s)&&!selected;
  const availableChoices=c?c.decision.map(d=>{
    const reason=!active(s)?'本班已打烊':selected?(selected.id===d.id?'已选择':'本班已做另一项选择'):supportTag(s,d,data);
    return {type:'sequel_choose',id:d.id,label:d.title,detail:d.detail,disabled:!!reason,reason,confirm:true};
  }):s.sequel?[]:[{type:'sequel_start',id:'ledger',label:'开启续章经营册',detail:'第 '+(s.day+1)+' 班开始。不会重置库存、产权、分店或早期剧情。'+
      (s.day>limit-SEQUEL_CHAPTERS.length?'此档剩余班数可能不足以见到所有续章。':'已编写 18 班新内容。'),
      disabled:!!blocked,reason:blocked,confirm:true}];
  const status=c?(available?'本班有协作可选':selected?'本班已确定协作':'本班已打烊'):
    pending?'下一班进入续章':s.sequel?'续章已走完，普通轮次继续':'续章未登记';
  return {enabled:!!s.sequel,chapter:c?chapterNumber(i):null,
    title:c?.title??(s.sequel?'续章经营册':'第七码头后续'),brief:c?.brief??(pending?'今天照原来的货单经营，下一班翻开新账。':s.sequel?'旧货与新账都保留，你可以继续营业。':
      '第 18 班起可选择继续，在新柜台回访、处理物权和选择特殊供货。正在营业的当天不改价。'),
    startsDay:s.sequel?.start??null,choices:availableChoices,status,receipts:[...(s.sequel?.receipts??[])],
  };
}

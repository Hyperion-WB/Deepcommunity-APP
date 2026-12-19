// Border Pawn's fictional overnight production, faction channels and deed routes.
export const CAREER_KEYS=Object.freeze(Object.fromEntries([
  ['career_enroll',['id']],['career_install',['id']],['career_order',['id']],['career_test',['id']],
  ['career_run',['id']],['career_exchange',['id']],['career_license',['id']],['career_trade',['id']],
  ['career_chain_install',['id']],['career_chain_run',['id']],['career_chain_sell',['id']],
  ['career_note',['id']],['career_case',['id']],['career_deed',['id']],['career_disposition',['id','stockId']],
]));
export const CAREER_VERSION='border-pawn-career-1';
const CAP=100_000;
const JOBS={
  reclaim:{name:'回收技师',text:'把筛出的废料在夜里拆成修理件；可转入原工坊，也可卖给商会。',starter:'reclaim'},
  water:{name:'水务检验员',text:'先抽样，后净化。干净水可以送水务站，也可以拿来育苗。',starter:'water'},
  grow:{name:'育苗师',text:'白天备清水和种球，跨两班出耐盐苗，街坊和公社都收。',starter:'grow'},
};
const MACHINE={
  reclaim:{label:'分解台',cost:52,day:2},
  water:{label:'净水站',cost:58,day:2},
  grow:{label:'育苗舱',cost:64,day:3},
  socket:{label:'第二路电位',cost:78,day:5},
};
const RESOURCE={scrap:'旧料包',raw:'原水',sample:'已检原水',clean:'净水',seed:'耐盐种球',seedling:'耐盐苗',parts:'车间零件'};
const DEAL={
  scrap:{resource:'scrap',label:'收旧料包',count:1,price:11},
  raw:{resource:'raw',label:'接一批原水',count:1,price:12},
  seed:{resource:'seed',label:'取一枚耐盐种球',count:1,price:9},
  clean:{resource:'clean',label:'订已检净水',count:1,price:23},
};
const RECIPES={
  reclaim:{day:2,label:'分拣旧料',cost:5,input:{scrap:1},output:{parts:2},duration:1},
  water:{day:2,label:'过滤已检原水',cost:6,input:{sample:1},output:{clean:2},duration:1},
  grow:{day:3,label:'栽入育苗舱',cost:4,input:{seed:1,clean:1},output:{seedling:2},duration:2},
};
// Additive recipes intentionally use separate inventory keys and journal actions.
const COMBINE={cost:35,day:5,id:'modular'};
const COMBINE_GOODS={filter:'净水滤芯',kit:'外堤育苗套件'};
const COMBINE_RECIPE={
  filter:{label:'压制滤芯',machine:'reclaim',needs:['reclaim','water'],power:1,days:1,cost:6,
    input:{clean:1,parts:1},output:{filter:2},price:30,buyer:'渡口饮水棚'},
  kit:{label:'组装育苗套件',machine:'grow',needs:['grow','socket'],power:2,days:2,cost:11,
    input:{filter:1,seedling:1},output:{kit:1},price:96,buyer:'外堤育苗站'},
};
const PERMITS={
  guild:{title:'商会循环标',text:'许可后可将车间零件按批交给商会；每班一笔。',cost:42,standing:3},
  locals:{title:'街坊供给约',text:'许可后有一条长期育苗供货线，也可把净水交给夜班互助处。',cost:40,standing:3},
  outpost:{title:'口岸检验章',text:'许可后检定记录可交档案站，用于定期口岸配水。',cost:46,standing:3},
};
const TRADES={
  pieces:{resource:'parts',count:1,faction:null,price:17,label:'给维修摊卖 1 枚车间零件'},
  cups:{resource:'clean',count:1,faction:null,price:23,label:'给候车室卖 1 单位净水'},
  sprout:{resource:'seedling',count:1,faction:null,price:31,label:'给邻店卖 1 筐耐盐苗'},
  guild:{resource:'parts',count:2,faction:'guild',price:62,label:'商会 · 交 2 枚循环件'},
  locals:{resource:'seedling',count:2,faction:'locals',price:91,label:'街坊公社 · 交 2 筐耐盐苗'},
  outpost:{resource:'clean',count:2,faction:'outpost',price:72,label:'口岸供水站 · 交 2 单位净水'},
};
const ENDINGS={
  private:{title:'铁柜灯亮',text:'你买下原主柜台。灯亮到几点，终于不再写在别人的租约上。',price:360,day:9},
  coop:{title:'街港共灯',text:'你让出旧窗边最好的灯位。街坊共同持有店面，谁轮值，谁便把总钥匙挂回原处。',price:220,day:10},
  archive:{title:'来路不再沉默',text:'契据和每一张交接副联放在一起。此铺保留档案窗口，不必用抹掉来路换取体面。',price:235,day:10},
};
const CASES=[
  {title:'同印的两张收据',story:'巡船厨师带来一册废弃航线卡。他愿意把账页压在门缝里，却不肯抄回执号。',a:'印章相同，但登记日里有一班并未出船。',b:'代管回执的借用编号有效，正本并未让渡。',correct:'return',wrong:'report',faction:'locals'},
  {title:'刻着双号的工具箱',story:'同一箱子侧面有两个号码，卖家报价很低，说是上一位柜主忘了撕贴纸。',a:'箱底有商会公布过的遗失号，和新贴的号不同。',b:'档案站的封签号亦吻合：这不是可售退役物。',correct:'report',wrong:'return',faction:'outpost'},
  {title:'站台遗失簿',story:'旅客拿来一本还被油纸包住的遗失物簿。前页记货，夹页却记了这批货的暂存链。',a:'车站机构名称是真的。',b:'当前持有人只可以归还，不能转卖。',correct:'return',wrong:'report',faction:'locals'},
  {title:'被取走的替班灯',story:'雨棚上游来人兜售带工位标签的旧灯；绳结是新换的。',a:'标签在档案站的失物页中刚挂出。',b:'交接纸曾被刮改，陌生签字不是调拨批准。',correct:'report',wrong:'return',faction:'outpost'},
];
const own=(x,k)=>Object.hasOwn(x,k);
const bag=()=>Object.fromEntries(Object.keys(RESOURCE).map(x=>[x,0]));
const clamp=(x,a,b)=>Math.min(b,Math.max(a,x));
const capRep=(s,k,delta)=>({...s.reputation,[k]:clamp((s.reputation?.[k]??0)+delta,-20,30)});
const rub=n=>n+' 营运银';
export const newCareer=()=>({
  enrolled:null,machines:[],inventory:bag(),jobs:[],receipts:[],licenses:[],orders:{},traded:{},
  trades:{locals:0,guild:0,outpost:0},caseStates:{},settled:{} ,judgments:0,reports:0,
  completions:{reclaim:0,water:0,grow:0},deed:null,expireCount:0,
});
const get=s=>s.career??newCareer();
const cycle=d=>d<4?-1:Math.floor((d-4)/4);
const activeCase=d=>{
  const index=cycle(d);
  if(index<0)return null;
  const start=4+index*4;
  return {index,start,due:start+2,...CASES[index%CASES.length]};
};
const currentCase=(s,c)=>{
  const x=activeCase(s.day);
  if(!x||x.due<s.day)return null;
  return {...x,...(c.caseStates[x.index]??{notes:[]})};
};
const mem=(c,i)=>c.inventory[i]??0;
const occupancy=(c,key)=>mem(c,key)+c.jobs.reduce((n,j)=>n+(j.output[key]??0),0);
const maxStock=12;
const material=k=>RESOURCE[k]??COMBINE_GOODS[k]??k;
const occupied=c=>c.jobs.reduce((n,j)=>n+(j.power??1),0);
const electrical=c=>c.machines.includes('socket')?2:1;
const jobMachine=j=>j.machine??j.id;
const combineReason=(s,c,k,maxDay)=>{
  const r=own(COMBINE_RECIPE,k)?COMBINE_RECIPE[k]:null;
  if(!r)return '工单不存在';
  if(!c.machines.includes(COMBINE.id))return '先安装组合机架';
  const missing=r.needs.filter(m=>!c.machines.includes(m));
  if(missing.length)return '先安装 '+missing.map(m=>MACHINE[m].label).join('、');
  if(c.jobs.some(j=>jobMachine(j)===r.machine))return MACHINE[r.machine].label+'正在运转';
  if(occupied(c)+r.power>electrical(c))return '空闲电位不足 '+r.power+' 路';
  if(s.day+r.days>maxDay)return '账册余量不够完工';
  for(const [m,n] of Object.entries(r.input))if(mem(c,m)<n)return '缺少 '+n+' '+material(m);
  for(const [m,n] of Object.entries(r.output))if(occupancy(c,m)+n>maxStock)return '成品仓位不足';
  return s.cash<r.cost?'现银不足 '+rub(r.cost):null;
};
const combineDesc=r=>Object.entries(r.input).map(([k,v])=>v+' '+material(k)).join(' + ')+' → '+
  Object.entries(r.output).map(([k,v])=>v+' '+material(k)).join(' + ')+'；占 '+r.power+' 路电位，隔 '+r.days+' 班交货。';
const mark=(c,receipt)=>[receipt,...c.receipts].slice(0,6);
function modify(c,values){
  return {...c.inventory,...Object.fromEntries(Object.entries(values).map(([k,n])=>[k,mem(c,k)+n]))};
}
export function careerRent(s,baseRent){
  const c=get(s);
  if(c.deed)return 0;
  if(!c.enrolled)return baseRent;
  return baseRent+Math.min(30,2*Math.max(0,Math.floor((s.day-c.enrolled.day)/2)));
}
export function nextCareer(s,day){
  const c=get(s);
  if(!c.enrolled)return c;
  let next=c;
  for(const j of c.jobs.filter(x=>x.day<=day)){
    next={...next,inventory:modify(next,j.output),completions:{...next.completions,[j.id]:(next.completions[j.id]??0)+1},
      receipts:mark(next,'第 '+day+' 班：'+j.label+'完工，入账 '+Object.entries(j.output).map(([k,v])=>v+' '+material(k)).join('、')+'。')};
  }
  const expired=activeCase(day-1);
  if(expired?.due===day-1&&!own(next.settled,expired.index)){
    next={...next,expireCount:next.expireCount+1,settled:{...next.settled,[expired.index]:'expired'},receipts:mark(next,'一份来路来不及核对，来人已走。无罚款，不影响营业。')};
  }
  return {...next,jobs:next.jobs.filter(x=>x.day>day)};
}
function deedReason(s,c,k){
  const d=ENDINGS[k];
  if(c.deed)return '本档已取得产权';
  if(s.day<d.day)return '第 '+d.day+' 班起可签';
  if(s.arrears>0)return '先在账簿补清欠租';
  if(k==='coop'&&(!c.licenses.includes('locals')||c.trades.locals<2))return '需有街坊供给约，并完成两笔公社供货';
  if(k==='archive'&&(!c.licenses.includes('outpost')||c.judgments<2))return '需口岸检验章和两笔证据齐整的复核案';
  if(s.cash<d.price)return '现银不足 '+rub(d.price);
  return null;
}
function quote(s,c,t){
  if(t.faction)return t.price;
  return t.price-[0,3,-1,2,-2][(s.day+mem(c,t.resource))%5];
}
const decisionRows={
  verify:['查两处证据','可按不同顺序核对，不用靠猜。'],
  return:['交还保管处','不赚差价；证据不完备时直接交还不会得到复核成果。'],
  report:['提交复核单','至少要查一处，错误上报会影响口岸关系。'],
  refuse:['谢绝这份货','不花银，也不需要承担后续处理。'],
};
const action=(type,id,title,extra={})=>({type,id,title,...extra});
const costs={
  career_enroll:(s,c,k)=>c.enrolled?'已登记职业':!own(JOBS,k)?'职业不存在':null,
  career_install:(s,c,k)=>!own(MACHINE,k)?'设备不存在':c.machines.includes(k)?'已安装':
    s.day<MACHINE[k].day?'第 '+MACHINE[k].day+' 班开放':s.cash<MACHINE[k].cost?'现银不足 '+rub(MACHINE[k].cost):null,
  career_order:(s,c,k)=>!own(DEAL,k)?'该批货不可用':c.orders[k]===s.day?'本班已收过此批次':
    occupancy(c,DEAL[k].resource)+DEAL[k].count>maxStock?'仓格已满，请先使用或出货':s.cash<DEAL[k].price?'现银不足 '+rub(DEAL[k].price):null,
  career_test:(s,c,k)=>k!=='water'?'仅支持原水检定':!c.machines.includes('water')?'安装净水站后可检定':
    mem(c,'raw')<1?'没有原水':occupancy(c,'sample')>=maxStock?'已检原水仓满':s.cash<3?'缺 3 银检定费':null,
  career_run:(s,c,k,maxDay)=>{
    const r=own(RECIPES,k)?RECIPES[k]:null;
    if(!r)return '该工序不存在';
    if(s.day<r.day)return '第 '+r.day+' 班开放';
    if(!c.machines.includes(k))return '先装 '+MACHINE[k].label;
    if(c.jobs.some(j=>jobMachine(j)===k))return '该机器正在运转';
    if(occupied(c)>=electrical(c))return '没有空闲电位，可升级第二路电位';
    if(s.day+r.duration>maxDay)return '本档营业班次将结束，来不及完成';
    for(const [x,n] of Object.entries(r.input))if(mem(c,x)<n)return '缺少 '+n+' '+RESOURCE[x];
    for(const [x,n] of Object.entries(r.output))if(occupancy(c,x)+n>maxStock)return '成品仓位不足';
    if(s.cash<r.cost)return '现银不足 '+rub(r.cost);
    return null;
  },
  career_chain_install:(s,c,k)=>k!==COMBINE.id?'设备不存在':c.machines.includes(k)?'已安装':
    s.day<COMBINE.day?'第 '+COMBINE.day+' 班开放':s.cash<COMBINE.cost?'现银不足 '+rub(COMBINE.cost):null,
  career_chain_run:combineReason,
  career_chain_sell:(s,c,k)=>!own(COMBINE_RECIPE,k)||!c.machines.includes(COMBINE.id)?'通路未开放':
    c.traded['chain-'+k]===s.day?'这位买家本班已收完':mem(c,k)<1?'尚未有成品':s.cash>=CAP?'银柜已满':null,
  career_exchange:(s,c,k)=>k!=='parts'?'仅可调拨车间零件':mem(c,'parts')<1?'缺少车间零件':s.parts>=20?'原工坊零件已满':null,
  career_license:(s,c,k)=>!own(PERMITS,k)?'许可不存在':c.licenses.includes(k)?'许可已取得':
    s.day<5?'第 5 班开放':(s.reputation?.[k]??0)<PERMITS[k].standing?'该阵营声望需达到 '+PERMITS[k].standing:s.cash<PERMITS[k].cost?'现银不足 '+rub(PERMITS[k].cost):null,
  career_trade:(s,c,k)=>{
    const t=own(TRADES,k)?TRADES[k]:null;
    if(!t)return '买家不存在';
    if(t.faction&&!c.licenses.includes(t.faction))return '先取得 '+PERMITS[t.faction].title;
    if(c.traded[k]===s.day)return '该买家本班已收完';
    return mem(c,t.resource)<t.count?'还缺 '+(t.count-mem(c,t.resource))+' '+RESOURCE[t.resource]:null;
  },
  career_note:(s,c,k)=>{
    const x=currentCase(s,c);
    return !['a','b'].includes(k)||!x?'本班没有可查的案子':own(c.settled,x.index)?'此案已结':x.notes.includes(k)?'这张凭据已看过':null;
  },
  career_case:(s,c,k)=>{
    const x=currentCase(s,c);
    return !['return','report','refuse'].includes(k)||!x?'本班没有可处理的案子':own(c.settled,x.index)?'此案已结':
      k==='report'&&!x.notes.length?'至少先核一处凭据':null;
  },
  career_deed:(s,c,k)=>!own(ENDINGS,k)?'契约不存在':deedReason(s,c,k),
  career_disposition:(s,c,k,maxDay,a)=>{
    const l=s.stock.find(x=>x.id===a.stockId);
    if(!['return','report'].includes(k)||!l||l.branchId||l.inWorkshop||l.listed||l.sealed)return '货物不在主店后架，或正在加工';
    if(!['disputed','missing'].includes(l.known))return '需要先从货架验出来路缺失或争议';
    if(k==='report'&&l.known!=='disputed')return '只凭来源缺失不能上报，建议先交回保管处';
    return null;
  },
};
const reasonFor=(s,c,t,k,m,a)=>
  s.phase!=='open'?'本班已经打烊':!c.enrolled&&t!=='career_enroll'?'先登记一项职业':
    !own(costs,t)?'玩法动作不存在':costs[t](s,c,k,m,a);
export function applyCareer({state:s,data,action:a,act,track,reject,maxDay=96}){
  const c=get(s), k=a.id, why=reasonFor(s,c,a.type,k,maxDay,a);
  if(why)return reject(s,why);
  const done=(message,patch={},r={},economics={})=>track(s,data,act,message,{...patch,career:{...c,...r}},economics);
  const spend=(n,message,r={},economics={})=>done(message,{cash:s.cash-n},r,{expenses:n,...economics});
  switch(a.type){
    case 'career_enroll':{
      const j=JOBS[k];
      return done('职业已登记：'+j.name+'。赠用第一台设备。',{},{enrolled:{id:k,day:s.day},machines:[j.starter]});
    }
    case 'career_install':return spend(MACHINE[k].cost,'装好 '+MACHINE[k].label+'。',{machines:[...c.machines,k]});
    case 'career_order':{
      const d=DEAL[k];
      return spend(d.price,d.label+'，已进车间原料仓。',{inventory:modify(c,{[d.resource]:d.count}),orders:{...c.orders,[k]:s.day}},{purchases:1});
    }
    case 'career_test':return spend(3,'采样记录完成；原水已检，须净化后才能出货。',{inventory:modify(c,{raw:-1,sample:1})});
    case 'career_run':{
      const r=RECIPES[k];
      return spend(r.cost,r.label+'已上机，第 '+(s.day+r.duration)+' 班交货。',{
        inventory:modify(c,Object.fromEntries(Object.entries(r.input).map(([i,n])=>[i,-n]))),
        jobs:[...c.jobs,{id:k,label:r.label,day:s.day+r.duration,output:r.output}],
      },{repairs:1});
    }
    case 'career_chain_install':return spend(COMBINE.cost,'已装好组合机架；常规设备与旧工单照常。',{machines:[...c.machines,k]});
    case 'career_chain_run':{
      const r=COMBINE_RECIPE[k], day=s.day+r.days;
      return spend(r.cost,r.label+'已上机，占 '+r.power+' 路电位；第 '+day+' 班完工。',{
        inventory:modify(c,Object.fromEntries(Object.entries(r.input).map(([i,n])=>[i,-n]))),
        jobs:[...c.jobs,{id:'chain-'+k,machine:r.machine,power:r.power,label:r.label,day,output:r.output}],
      },{repairs:1});
    }
    case 'career_chain_sell':{
      const r=COMBINE_RECIPE[k], income=Math.min(CAP-s.cash,r.price);
      return done(r.buyer+'收走 1 '+material(k)+'，实收 '+rub(income)+'。',{cash:s.cash+income},{
        inventory:modify(c,{[k]:-1}),traded:{...c.traded,['chain-'+k]:s.day},
        receipts:mark(c,'第 '+s.day+' 班，交货给'+r.buyer+'：'+material(k)+' '+rub(income)+'。')
      },{revenue:income,trades:1});
    }
    case 'career_exchange':return done('车间 1 枚零件已转入店内修理仓。',{parts:s.parts+1},{inventory:modify(c,{parts:-1})});
    case 'career_license':return spend(PERMITS[k].cost,'已取得 '+PERMITS[k].title+'。',{licenses:[...c.licenses,k]});
    case 'career_trade':{
      const t=TRADES[k], income=quote(s,c,t);
      return done(t.label+'，实收 '+rub(income)+'。',{
        cash:Math.min(CAP,s.cash+income),reputation:t.faction?capRep(s,t.faction,1):s.reputation,
      },{inventory:modify(c,{[t.resource]:-t.count}),traded:{...c.traded,[k]:s.day},trades:t.faction?{...c.trades,[t.faction]:c.trades[t.faction]+1}:c.trades},{revenue:income,trades:1});
    }
    case 'career_note':{
      const x=currentCase(s,c);
      return done(x[k],{},{caseStates:{...c.caseStates,[x.index]:{notes:[...x.notes,k]}}});
    }
    case 'career_case':{
      const x=currentCase(s,c), met=x.notes.length===2&&x.correct===k, declined=k==='refuse';
      const payout=met?(k==='report'?18:12):0;
      const reported=k==='report';
      const result=met?'证据和去向都核上了，港务记入一笔完整复核。':declined?'这份货谢绝，不计风险。':reported?'现有证据撑不起上报，口岸记下一笔误报。':'已送回临时保管处；证据不足或去向不匹配，本案不计完整复核。';
      return done(result,{
        cash:Math.min(CAP,s.cash+payout),
        reputation:met?capRep(s,x.faction,2):reported?capRep(s,'outpost',-1):s.reputation,
        riskOffset:met?Math.max(-10,(s.riskOffset??0)-1):s.riskOffset,
      },{settled:{...c.settled,[x.index]:met?'verified':declined?'refused':k},judgments:c.judgments+Number(met),reports:c.reports+Number(met&&reported),receipts:mark(c,'第 '+s.day+' 班 · '+x.title+'：'+result)},payout?{revenue:payout}:{});
    }
    case 'career_disposition':{
      const l=s.stock.find(x=>x.id===a.stockId), report=k==='report', faction=report?'outpost':'locals', amount=report?10:7;
      return done((report?'档案站收走争议旧物':'街坊保管窗接回待核货')+'；登记支援费 '+rub(amount)+'，不按原价回购。',{
        stock:s.stock.filter(x=>x!==l),cash:Math.min(CAP,s.cash+amount),reputation:capRep(s,faction,1),
        history:[...(s.history??[]),{day:s.day,itemId:l.itemId,stockId:l.id,outcome:report?'reported':'returned',amount}].slice(-144),
      },{receipts:mark(c,'第 '+s.day+' 班：'+(report?'上报争议库存':'交回待核库存')+' · '+(data.items.find(x=>x.id===l.itemId)?.name??'货物'))},{revenue:amount});
    }
    case 'career_deed':{
      const d=ENDINGS[k];
      return spend(d.price,'【'+d.title+'】'+d.text+' 主店不再交租，可以继续经营。',{deed:{id:k,day:s.day,title:d.title,text:d.text}});
    }
    default:return reject(s,'未识别该职业动作');
  }
}
export function careerView(s,data,maxDay=96){
  const c=get(s);
  const option=(type,id,title,detail,extra={})=>{
    const reason=reasonFor(s,c,type,id,maxDay,{id,...extra});
    return action(type,id,title,{detail,disabled:!!reason,reason,confirm:true,...extra});
  };
  const entry=(id,title,text,status,actions=[],extra={})=>({id,title,text,status,actions,...extra});
  const panel=(id,title,text,entries)=>({id,title,text,entries});
  const enrolled=c.enrolled?JOBS[c.enrolled.id].name:null;
  const job=c.jobs.map(j=>j.label+'（第 '+j.day+' 班完成）').join(' · ');
  const slots=electrical(c);
  const resources=Object.entries(RESOURCE).map(([k,name])=>name+' '+mem(c,k)).join(' · ');
  const professions=panel('professions','执业登记',c.enrolled?
    '职业已登记，不限制再开其他行业。三类设备的利润、周转速度和供货路线不同。':
    '任选一种职业，免费领用第一台机器。登记才启用逐班上涨的主柜租约；原玩法和旧档不受影响。',
    Object.entries(JOBS).map(([k,x])=>entry(k,x.name,x.text,c.enrolled?.id===k?'已登记':c.enrolled?'可另购设备':'免费登记',
      c.enrolled?[]:[option('career_enroll',k,'登记为'+x.name,'送 '+MACHINE[x.starter].label+'；登记后主柜租约每两班加 2 银，上限加 30 银。')])));

  const machines=panel('machines','隔班机房','电位 '+occupied(c)+'/'+slots+'。'+(job||'暂无在制。')+' 原料仓和原经营货架分开，车间零件可直接调入原工坊。',[
    entry('bins','机房库存',resources,'每种物料最多 12 份，包括已为在制批次预留的成品位。',[
      option('career_exchange','parts','调 1 枚零件进修理仓','车间减 1 枚，原工坊加 1 枚。',{confirm:false}),
    ]),
    entry('supply','原料订货','每种原料每班只可收一批。采购净水可以降低育苗师开局门槛，但压缩利润。','采购后立即入机房原料仓。',
      Object.entries(DEAL).map(([k,d])=>option('career_order',k,d.label+' · '+d.price+' 银',rub(d.price)+' 换 '+d.count+' '+RESOURCE[d.resource]+'。'))),
    ...Object.entries(MACHINE).map(([k,m])=>{
      const r=RECIPES[k], installed=c.machines.includes(k);
      const description=r?Object.entries(r.input).map(([x,n])=>n+' '+RESOURCE[x]).join(' + ')+' → '+
        Object.entries(r.output).map(([x,n])=>n+' '+RESOURCE[x]).join(' + ')+'；每批 '+r.cost+' 银，隔 '+r.duration+' 班出货。':
        '开第二路电位后可并行开两台机器，同一机器仍只能排一批。';
      const actions=installed?[]:[option('career_install',k,'安装'+m.label+' · '+m.cost+' 银','第 '+m.day+' 班起，安装费 '+rub(m.cost)+'。')];
      if(r&&installed){
        if(k==='water')actions.push(option('career_test','water','检定 1 份原水 · 3 银','已检原水仍不可饮用或出售，需走过滤。'));
        actions.push(option('career_run',k,r.label+' · '+r.cost+' 银',description));
      }
      return entry(k,m.label,description,installed?'已安装':'待安装',actions);
    }),
    ...(c.receipts.length?[entry('work-ledger','最近机房与案台回执',c.receipts.join('\n'),'记录只随游戏班次推进。')]:[]),
  ]);
  const modular=c.machines.includes(COMBINE.id);
  const chain=panel('chain','组合生产线','用旧机房的净水、零件和苗木做新批次。电位与原有工序共用，完工不靠现实时间。',[
    !modular?entry('layout','选装组合机架','机架不是独立电源：安装后用原机房的设备和电位。','第 5 班起 · 一次性 35 银',[
      option('career_chain_install',COMBINE.id,'安装组合机架 · 35 银','一次性付款；零件、原料和原工单不会改动。')
    ]):entry('layout','组合机架','净水滤芯 '+mem(c,'filter')+' · 外堤育苗套件 '+mem(c,'kit'),
      '电位 '+occupied(c)+' / '+slots+' · '+(job||'暂无在制。')),
    ...Object.entries(COMBINE_RECIPE).map(([k,r])=>entry(k,r.label,combineDesc(r),
      r.needs.map(m=>MACHINE[m].label).join(' + '),modular?[
        option('career_chain_run',k,r.label+' · '+r.cost+' 银',combineDesc(r)+'需 '+rub(r.cost)+'，原料立即扣除，成品在下一阶段完工。'),
        option('career_chain_sell',k,'交 '+COMBINE_GOODS[k]+' · '+Math.min(CAP-s.cash,r.price)+' 银',
          r.buyer+'本班收 1 份，交货后不会用于后续工序。')
      ]:[],{badge:k==='filter'?'可卖或留作原料':'优先级：占满两路电位'})),
  ]);
  const market=panel('market','职业市场','现结供应只有在库存和许可核验后入账。公开顾客的价格随班次与库存变动，许可渠道按批次定价。',[
    entry('public','普通供货窗','维修摊、候车室、邻店按件收货。','每位买家每班只收一次。',
      Object.entries(TRADES).filter(([,t])=>!t.faction).map(([k,t])=>option('career_trade',k,t.label+' · '+quote(s,c,t)+' 银','交货立即收款，不会重复卖出库存。'))),
    ...Object.entries(PERMITS).map(([k,p])=>{
      const t=TRADES[k];
      return entry(k,p.title,p.text,'声望 '+(s.reputation?.[k]??0)+' / '+p.standing+' · 已供 '+c.trades[k]+' 笔',
        c.licenses.includes(k)?[option('career_trade',k,t.label+' · '+t.price+' 银','完成此笔提升对应阵营声望。')]:
          [option('career_license',k,'申领许可 · '+p.cost+' 银','第 5 班后，声望 '+p.standing+'，支付 '+rub(p.cost)+'。')]);
    }),
  ]);
  const x=currentCase(s,c);
  const closed=x&&own(c.settled,x.index);
  const items=data.items??[];
  const intake=panel('intake','来路复核案台','证据会改变归还和上报的结果。已有库存也可在这里处理。可以拒绝，不必为了多赚一笔接来路不清的货。',[
    x?entry('case-'+x.index,x.title,[x.story,...x.notes.map(n=>'已核：'+x[n])].join('\n'),closed?
      '此案已结：'+({verified:'证据匹配',return:'已交回',report:'误报',refused:'已谢绝'})[c.settled[x.index]]:
      '第 '+x.due+' 班打烊后截止 · 已核 '+x.notes.length+'/2',
      closed?[]:[
        option('career_note','a','核对货物的外部记录','记录到案台，不支付银钱。',{confirm:false}),
        option('career_note','b','核对交接副联','记录到案台，不支付银钱。',{confirm:false}),
        ...Object.entries(decisionRows).filter(([k])=>k!=='verify').map(([k,[title,d]])=>option('career_case',k,title,d)),
      ]):entry('waiting','暂无复核案','第 4 班起每隔 4 班来一件，每件保留三个班次。错过只记一笔，不罚银。','完成的复核案：'+c.judgments),
    ...s.stock.filter(l=>!l.branchId&&!l.inWorkshop&&!l.listed&&!l.sealed&&['missing','disputed'].includes(l.known)).map(l=>
      entry(l.id,items.find(x=>x.id===l.itemId)?.name??'待核库存',
        l.known==='disputed'?'已取得争议证据，可以送达档案站复核。':'缺出处证明；仅缺资料不能当作争议上报。',
        '在主店后架 · 仍计入现有库存',[
          option('career_disposition','return','交回保管窗 · 7 银','货物会离库；不等于按买入价回购。',{stockId:l.id}),
          option('career_disposition','report','递交争议物 · 10 银','货物会离库，档案站接收凭据。',{stockId:l.id}),
        ])),
  ]);
  const deeds=panel('deeds','主店产权',c.deed?'取得产权后继续经营；主店租金归零，仍须经营好分店与各地关系。':
    '按成果选一项契约，不用把三条线都走完。即使暂时没钱也不会强制删档。',[
    ...(c.deed?[entry('ending',c.deed.title,c.deed.text,'第 '+c.deed.day+' 班完成 · 结局后继续经营')]:
      Object.entries(ENDINGS).map(([k,d])=>entry(k,d.title,
        k==='private'?'独立买下店面。':k==='coop'?'需街坊供给约 + 2 笔公社供货。':'需口岸检验章 + 2 笔完整复核。','第 '+d.day+' 班起 · '+d.price+' 银 · 欠租为零',
        [option('career_deed',k,'签订契约 · '+d.price+' 银','选择本档的一条产权结局；主店免租，不影响分店。')]))),
  ]);
  return {intro:enrolled?'现职：'+enrolled+' · '+(c.deed?'主店已取得产权':'主店仍在租期'):
    '旧行商可以先看看，再决定要不要登记职业。',panels:[professions,machines,...(enrolled?[chain]:[]),market,intake,deeds]};
}

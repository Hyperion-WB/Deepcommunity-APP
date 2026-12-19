// Memory for recurring patrons: independent opt-in journal extension. Only an actual
// accepted checkout can start or advance a path; a request alone never reserves stock.
export const RETURNING_KEYS=Object.freeze({returning_enable:['id'],returning_reply:['id']});
export const RETURNING_VERSION=1;
const ROUTES=[
  {
    id:'night-tea',title:'汀阿姨的夜班摊',buyer:'汀阿姨',faction:'locals',
    triggerBuyer:'d1-locals-kettle',triggerItem:'stock-tea-kettle',triggerName:'双嘴夜班壶',
    intro:'把双嘴夜班壶卖给汀阿姨的夜车摊。她会带着这笔付款回执回来。',
    finale:'暖水和钟都在按时替人等车。汀阿姨说，留到末班的人终于不是漏掉的那一个。',
    steps:[
      {delay:2,due:5,item:'stock-pocket-clock',task:'薄挂钟',budget:128,known:'clear',
        message:'那把壶的厚嘴给慢车班留着，细嘴刚好不洒。你能找一只准点的挂钟吗？来路要核清，下班后的借用柜也要知道它属于谁。'},
      {delay:1,due:7,item:'stock-blanket-box',task:'晚车薄绒保温匣',budget:167,known:'clear',
        message:'挂钟开始报点以后，有人把空位留给靠末班车的人。我想再摆个保温匣，夜车来前能给人留一点热气。'},
    ],
  },
  {
    id:'shop-class',title:'小咸的夜学工位',buyer:'小咸',faction:'guild',
    triggerBuyer:'d1-parts-open',triggerItem:'stock-roller-cage',triggerName:'丝线滚轮托',
    intro:'验清滚轮托的来源并卖给修门学徒小咸。他在意的是别人能否按同一标记复现。',
    finale:'最后一次上课，小咸在工具布上画了它们的编号。下一位学徒可以直接照着这份账做。',
    steps:[
      {delay:1,due:3,item:'stock-brass-rail',task:'两个青铜导轨座',budget:115,known:'clear',
        message:'师傅把上次的滚轮托借给新手了。还差能并用的旧导轨，不要把两条修整得像来自同一张新图。'},
      {delay:1,due:6,item:'stock-sleeve-belt',task:'短结工织限宽带',budget:109,known:'clear',
        message:'两条旧轨已经对上了。工位现在要一条临时限宽带；磨损可以留着，凭据要和那张收条一样齐。'},
    ],
  },
  {
    id:'quiet-record',title:'徐白的匿名借用柜',buyer:'徐白',faction:'outpost',
    triggerBuyer:'d1-doc-open',triggerItem:'stock-brass-token',triggerName:'两色薄铜候位牌',
    intro:'把来路核清、保持原貌的两色候位牌卖给夜岗清点人徐白。之后的收据仍不要写乘客姓名。',
    finale:'徐白把空名签贴在见证窗的内侧。以后要查的是人和物有没有交到正确的人手里，而不是追问他是谁。',
    steps:[
      {delay:2,due:5,item:'stock-ticket-fold',task:'待更正的旧票册',budget:165,known:'clear',preserve:true,
        message:'铜牌让我们恢复了原来的候位图，不用问每一位访客的名字。还缺那本票册；原墨迹和空白栏要一起留下。'},
      {delay:1,due:7,item:'stock-archive-fob',task:'去齿见证样模',budget:172,known:'clear',preserve:true,
        message:'空白的那一页已经留住。只差一个没有实际开锁权的见证样模，把钥形的权利和证物本身分开。'},
    ],
  },
];
const own=(o,k)=>Object.hasOwn(o,k);
const make=()=>({enabled:false,paths:{},receipts:[]});
const read=s=>s?.returning??make();
const byId=id=>ROUTES.find(x=>x.id===id);
const capture=r=>({...r});
const rowAt=(p,i,d,firstPrice)=>({index:i,scheduled:d+p.steps[i].delay,until:d+p.steps[i].due,checkedAt:null,declinedAt:null,stage:'invited',firstPrice,lastSale:d});
const totalShifts=96, lastIntro=85;
const deadline=(record)=>Math.min(totalShifts,record.until);
function statusFor(s,r){
  if(!r)return 'waiting';
  if(r.stage==='done'||r.stage==='declined')return r.stage;
  if(s.day>deadline(r))return 'expired';
  if(s.day<r.scheduled)return 'scheduled';
  return r.stage==='accepted'?'accepted':'invited';
}
function store(c,base,p,r,message,day){
  return {...c,enabled:true,paths:{...c.paths,[p.id]:r},receipts:[{plan:p.id,day,message},...(base.receipts??[])].slice(0,15)};
}
function bookingMessage(p,r,day,amount){
  const step=p.steps[r.index];
  const previous=r.index===0?p.triggerName:p.steps[r.index-1].task;
  return p.buyer+'带着第 '+r.lastSale+' 班「'+previous+'」的 '+r.firstPrice+' 银收据回来。'+step.message+'（第 '+day+' 班）';
}
const nativeID=(s,p,r)=>'d'+s.day+'-returning-'+p.id+'-'+(r.index+1);
const introId=(s,p)=>'d'+s.day+'-returning-intro-'+p.id;
export function returningOffers(s,data){
  const c=read(s);
  if(!c.enabled||s.phase!=='open')return [];
  const d=data.days?.[(s.day-1)%data.days.length];
  return ROUTES.flatMap(p=>{
    const r=c.paths[p.id], status=statusFor(s,r);
    const intro=!r&&s.day>=2&&s.day<=lastIntro;
    if(!intro&&status!=='accepted')return [];
    const itemId=intro?p.triggerItem:p.steps[r.index].item;
    const item=data.items?.find(x=>x.id===itemId);
    if(!item||s.stock.some(l=>l.itemId===item.id)||d?.offers?.some(o=>(o.itemId??o.item)===item.id))return [];
    const marker=intro?'intro':String(r.index+1), id='return-stock-'+p.id+'-'+marker;
    if(s.bought.includes('d'+s.day+'-'+id))return [];
    return [{id,itemId:item.id,supplier:p.buyer+' · 回访簿货源',stopName:'回访补货',
      ask:Math.round(item.base*(intro ? 0.9 : 0.94)),note:intro?'库存线索仍需自己核对。':'只是普通货源，不是自动交付预约。'}];
  });
}
export function returningBuyers(s,data){
  const c=read(s);
  if(!c.enabled||s.phase!=='open')return [];
  return ROUTES.flatMap(p=>{
    const r=c.paths[p.id];
    if(!r&&s.day>=2&&s.day<=lastIntro&&data.items?.some(x=>x.id===p.triggerItem)){
      return [{id:introId(s,p),name:p.buyer+' · 初次采购',wants:[p.triggerItem],budget:p.steps[0].budget-15,
        faction:p.faction,requiresEvidence:'clear',preserve:p.id==='quiet-record',note:p.intro,returningIntroPlan:p.id}];
    }
    if(statusFor(s,r)!=='accepted')return [];
    const step=p.steps[r.index];
    if(!data.items?.some(x=>x.id===step.item))return [];
    return [{id:nativeID(s,p,r),name:p.buyer+' · 回访订单',wants:[step.item],budget:step.budget,
      faction:p.faction,requiresEvidence:step.known,preserve:!!step.preserve,
      note:bookingMessage(p,r,s.day),returningPlan:p.id,returningStep:r.index}];
  });
}
// Called only on the accepted native sale branch, never for a failed quotation.
export function recordReturningSale(s,{buyer,lot,item,amount}){
  const c=read(s);
  if(!c.enabled||!buyer||!lot||!item||!Number.isSafeInteger(amount)||amount<1)return {};
  const before=c.paths;
  if(buyer.returningPlan){
    const p=byId(buyer.returningPlan), r=p&&before[p.id];
    if(!r||statusFor(s,r)!=='accepted'||nativeID(s,p,r)!==buyer.id||item.id!==p.steps[r.index].item)return {};
    const step=p.steps[r.index];
    if(lot.known!==step.known||(step.preserve&&lot.repaired))return {};
    if(r.index===p.steps.length-1){
      return {returning:store(c,c,p,{...r,stage:'done',finalDay:s.day,finalAmount:amount,completedSales:[...r.completedSales,{item:item.id,day:s.day,price:amount}]},
        '已交「'+step.task+'」 · '+amount+' 银。'+p.finale,s.day)};
    }
    return {returning:store(c,c,p,{...rowAt(p,r.index+1,s.day,amount),completedSales:[...r.completedSales,{item:item.id,day:s.day,price:amount}]},
      '已交「'+step.task+'」 · '+amount+' 银。'+p.buyer+'留下了下一次回访日期。',s.day)};
  }
  const first=ROUTES.find(p=>!own(before,p.id)&&s.day<=lastIntro&&(buyer.id==='d'+s.day+'-'+p.triggerBuyer||buyer.id===introId(s,p))&&item.id===p.triggerItem);
  if(!first)return {};
  return {returning:store(c,c,first,{...rowAt(first,0,s.day,amount),completedSales:[{item:item.id,day:s.day,price:amount}]},
    '已留「'+first.triggerName+'」的成交回执，'+first.buyer+'计划回访。',s.day)};
}
export function applyReturning({state:s,data,action,act,track,reject}){
  const c=read(s);
  if(s.phase!=='open')return reject(s,'本班已经打烊。');
  if(action.type==='returning_enable'){
    if(c.enabled||action.id!=='ledger')return reject(s,'回访簿已启用或该账页不存在。');
    return track(s,data,act,'回访簿已打开。之后真实成交才会让买主记住你，不倒填旧订单。',{returning:{...c,enabled:true}});
  }
  if(action.type!=='returning_reply'||!c.enabled)return reject(s,'找不到这条回访邀约。');
  const matches=/^(night-tea|shop-class|quiet-record)-(accept|decline)$/.exec(action.id);
  if(!matches)return reject(s,'无法辨认这份回访邀约。');
  const p=byId(matches[1]), r=c.paths[p.id];
  if(statusFor(s,r)!=='invited')return reject(s,'还没到回访日、已答复或窗口已关闭。');
  if(matches[2]==='decline'){
    const message='婉拒了'+p.buyer+'这份预约。没有占用库存、不扣营运银。';
    return track(s,data,act,message,{returning:store(c,c,p,{...r,stage:'declined',declinedAt:s.day},message,s.day)});
  }
  return track(s,data,act,'已接'+p.buyer+'的预约。先验货、再摆上展示位、到货架向回访买主报价。',{returning:{...c,paths:{...c.paths,[p.id]:{...r,stage:'accepted',checkedAt:s.day}}}});
}
export function returningView(s,data){
  const c=read(s);
  return {enabled:c.enabled,info:'记住真正成交的人与货，不倒填旧交易。预约不会自动扣钱或占货；挂上展示位后才能报价。老账启用后可直接从当前班的初次采购开始。',
    actions:c.enabled?[]:[{type:'returning_enable',id:'ledger',title:'打开回访簿',label:'打开回访簿',detail:'从现在起，普通柜台的真实成交可开启独立的客户回访；旧账不倒填。',disabled:s.phase!=='open',reason:s.phase==='open'?null:'本班已经打烊',confirm:false}],
    receipts:[...c.receipts],
    stories:ROUTES.map(p=>{
      const r=c.paths[p.id], status=statusFor(s,r);
      const stage=r?p.steps[r.index]:null;
      const choices=status==='invited'&&s.phase==='open';
      const label=status==='waiting'?'尚未成交唤起':status==='scheduled'?'等待回访':
        status==='invited'?'带收据登门':status==='accepted'?'已接预约，等待成交':
        status==='done'?'两次回访已完成':status==='declined'?'已婉拒':'已错过回访';
      const intro=status==='waiting'?p.intro+(s.day>=2&&s.day<=lastIntro?' 开簿后，无需等下一轮排班；现成货单也会发到柜台。':''):status==='done'?p.finale:status==='declined'?'预约已取消，未转让任何货物。':
        status==='expired'?'超过预约期限。客人已经走了；手头货物仍可正常出售。':
        status==='scheduled'?'第 '+r.lastSale+' 班的交易已记入回访簿。'+p.buyer+'会在约定日期凭原收据回来。':bookingMessage(p,r,s.day);
      const expected=stage&&(status==='invited'||status==='accepted')?data.items?.find(x=>x.id===stage.item)?.name??stage.task:null;
      return {id:p.id,title:p.title,note:intro,text:intro,status:label,statusKind:status,visitDay:r?.scheduled??null,due:r?deadline(r):null,
        expected,expectedCondition:expected?(stage.preserve?'来路核清，保留原貌':'来路核清'):null,
        previous:r?.completedSales.map(capture)??[],
        actions:choices?[
          {type:'returning_reply',id:p.id+'-accept',title:'接受预约',label:'接受预约',detail:'只答复邀约；实际出货仍使用货架交易。',confirm:false},
          {type:'returning_reply',id:p.id+'-decline',title:'婉拒预约',label:'婉拒预约',detail:'这条后续到此为止，其他买主与已有货物不受影响。',confirm:true},
        ]:[]};
    })};
}

const svgNS="http://www.w3.org/2000/svg";
const pages=[
  {
    type:"cover",title:"夜班手册",kicker:"深夜回收站 · 装订本",
    text:"桌上的旧货都有去处。今晚只需接一条能跑的线。",
    stamp:"卷帘门内传阅",
  },
  {type:"toc",title:"目录",kicker:"TRANSMISSION INDEX",text:"按页翻，也可以直接跳到要找的条目。"},
  {
    title:"先看委托，再接第一条线",kicker:"01 / 接单",
    text:"每张委托都有明确目标。来料是起点，交付口是终点，中间由你铺设备。不是每一格都要填满。",
    diagram:[["source","来料"],["repair","维修"],["belt","运送"],["sink","交付"]],
    steps:["在「当前目标」看要交什么，以及数量。点固定来料或交付格，检查它们能供、能收什么。","选「维修台」，点来料右边的空位；选「传送带」，把后面的空位连到交付口。"],
    tip:"第一单先别绕路。确认设备箭头从来料一路指向交付口。",
  },
  {
    title:"把机器摆到对的地方",kicker:"02 / 布线",
    text:"点设备按钮选工具，再点工坊格子放下。固定工位不能移，已摆机器可以覆盖或用橡皮移除。",
    steps:["用「旋转」改变将要摆放的朝向，桌面也可按 R。要改已放设备，先选同一台机器，再按新朝向放到原格。","从设备箭头的后方或侧面来货。转向带只接两侧；直行找普通传送带。","用「撤销」回退一次摆放操作。「重置试跑」只清运行结果，不拆产线。"],
    tip:"桌面也能用 Tab 进工坊、方向键走格子、Enter 摆放。",
  },
  {
    title:"新设备不是越多越好",kicker:"03 / 设备",
    text:"机器随着订单解锁，不用花菜园金币。设备消耗的是每关独立的工位预算。先留机位，确认原料再布线。",
    list:["维修台修故障件；质检台直出合格件，故障件从相对右侧走返修。","分流器在正前和相对右侧分货；分拣器让匹配类别直行，剩下的右转。可设置直行类别。","配对台把两件同款合格货组合；装箱台处理已质检的单件或已经配对的货。","储能器充放电，不负责搬运。缺电关卡先看供电上限。"],
    tip:"如果两条路都通，再比哪条更省空间、哪条更抗堵。",
  },
  {
    title:"停在堵点，看货堵在哪",kicker:"04 / 排故",
    text:"点「试跑产线」可以观看样品运输，点击「暂停试跑」或「单步」可以慢慢看。试跑不会花金币。",
    list:["有堵点时，选「查看」再点标红格子，就能看缺电、出货方向不通、收货口不接这批货等原因；不会误改布局。","先找第一处停住的货，再检查后面一个格子。不必把整条线拆掉重来。","试跑达标后还要点「完成委托」。看到交付回执，才解锁下一张主线。"],
    tip:"有时下游只是短暂满载，不用一看到货排队就拆线。",
  },
  {
    title:"卷帘门一直为你留着",kicker:"05 / 进度",
    text:"从「值班簿」回看已交付订单、继续下一张主线，也能进入已解锁支线。想回来看旧对白，随时打开已完成的委托。",
    scene:"cinema",
    list:["安卓版完整保留像素画面和全部材料，不提供简洁视图。","布局与完成记录存在这台设备的 App 数据中，不与网页版或另一台手机同步。清除应用数据或卸载会移除本机记录。"],
    tip:"离开页面时试跑会暂停。没有必须当天打卡的订单，也不用盯着工坊刷库存。",
  },
  {
    title:"同一条线，可以有两种修法",kicker:"06 / 蓝图与共建",
    text:"点「分享产线方案」复制方案码，别人可以在同一委托试改。导入后在临时试跑里操作，不会替换自己的布置或完成正式订单。",
    scene:"tram",
    list:["想把讨论带到群里，可以发方案码加一句具体卡点，例如「这台质检一满就堵，你会把分流放哪？」","站内蓝图链接与群共建报名要去社区网页版使用；安卓版只提供可手动分享的本机方案码。"],
    tip:"本机挑战没有在线榜单或群进度；每周同题仍可在本机练。",
  },
  {
    title:"金币买招牌，不买机器速度",kicker:"07 / 金币与 Mod",
    text:"菜园金币外观是网页版站内功能，安卓版不会扣币。产线、工位、通关与试跑成绩不靠金币加成。",
    list:["Mod 先开放制作指南和示例格式。可以先准备自创地图、订单和对白包，上传入口暂未开放。","开放后再交管理员或超级管理员审核；你写的内容在独立沙盒运行，不改正式存档、金币或榜单。"],
    link:true,tip:"不要照抄别人素材。先用示例和说明检查自己写的数据。",
  },
  {
    title:"贴在值班桌角的小抄",kicker:"08 / 快速复查",
    diagram:[["source","看来料"],["belt","摆线"],["test","试跑"],["sink","交付"]],
    list:["看清要交付的品类和数量。","选择设备，排方向，接到交付口。","试跑失败，单步找堵点。用「查看」读原因，再改一处。","达标后点「完成委托」，从值班簿换单。"],
    tip:"第一次开工，从「最高分还在里面」开始。",
    back:true,
  },
];

const id=x=>document.getElementById(x);
const dialog=id("night-handbook");
if(dialog){
  const stage=id("handbook-stage"), spread=id("handbook-spread");
  const previous=id("handbook-prev"), next=id("handbook-next");
  const narrow=window.matchMedia("(max-width: 660px)");
  const reduced=window.matchMedia("(prefers-reduced-motion: reduce)");
  const el=(tag,text,cls)=>{
    const node=document.createElement(tag);
    if(text)node.textContent=text;
    if(cls)node.className=cls;
    return node;
  };
  function machine(type){
    const art=document.createElementNS(svgNS,"svg");
    const use=document.createElementNS(svgNS,"use");
    art.setAttribute("viewBox","0 0 16 16");
    art.setAttribute("aria-hidden","true");
    art.setAttribute("focusable","false");
    use.setAttribute("href","./assets/machines.svg#"+type);
    art.append(use);
    return art;
  }
  let page=0;
  let timer, turning=false, gesture=null, suppressClickUntil=0;
  const folio=i=>String(i+1).padStart(2,"0");
  const pageWidth=()=>narrow.matches?1:2;
  function drawPage(i,left){
    const data=pages[i];
    const leaf=el("article",null,"handbook-page "+(left?"is-left":"is-right")+(data.type==="cover"?" handbook-cover":""));
    leaf.dataset.page=String(i+1);
    leaf.setAttribute("aria-label","第 "+(i+1)+" 页："+data.title);
    leaf.append(el("p",data.kicker,"handbook-kicker"));
    if(data.type==="cover"){
      const emblem=el("div",null,"handbook-emblem");emblem.append(machine("repair"));leaf.append(emblem);
    }
    leaf.append(el("h3",data.title));
    if(data.text)leaf.append(el("p",data.text));
    if(data.stamp)leaf.append(el("div",data.stamp,"handbook-stamp"));
    if(data.scene)leaf.append(el("div",null,"handbook-scene handbook-scene-"+data.scene));
    if(data.diagram){
      const diagram=el("div",null,"handbook-diagram");
      for(const [index,[kind,name]] of data.diagram.entries()){
        if(index){const arrow=el("i","→");arrow.setAttribute("aria-hidden","true");diagram.append(arrow);}
        const cell=el("span");cell.append(machine(kind),document.createTextNode(name));diagram.append(cell);
      }
      leaf.append(diagram);
    }
    if(data.steps||data.list){
      const list=el(data.steps?"ol":"ul");
      for(const text of data.steps??data.list)list.append(el("li",text));
      leaf.append(list);
    }
    if(data.type==="toc"){
      const toc=el("div",null,"handbook-toc");
      for(let p=2;p<pages.length;p++){
        const option=el("button");
        option.type="button";
        option.append(el("span",pages[p].title),el("span",folio(p)));
        option.onclick=()=>move(p);
        toc.append(option);
      }
      leaf.append(toc);
    }
    if(data.link){
      const a=el("a","打开 Mod 制作指南","handbook-guide");
      a.href="./mod-guide.html";
      leaf.append(a);
    }
    if(data.tip)leaf.append(el("p",data.tip,"handbook-tip"));
    if(data.back){
      const b=el("button","合上手册，开始夜班","handbook-guide");
      b.type="button";b.onclick=()=>dialog.close();leaf.append(b);
    }
    leaf.append(el("span",folio(i),"handbook-no"));
    return leaf;
  }
  let activeAnim=[];
  const clearAnimation=()=>{
    clearTimeout(timer);timer=undefined;
    for(const node of activeAnim)node.remove();
    activeAnim=[];turning=false;
  };
  function draw(){
    const n=pageWidth(), start=n===1?page:Math.floor(page/n)*n;
    const indices=Array.from({length:n},(_,i)=>start+i).filter(i=>i<pages.length);
    spread.replaceChildren(...indices.map((i,j)=>drawPage(i,j===0)));
    id("handbook-count").textContent=indices.map(folio).join("–")+" / "+folio(pages.length-1);
    previous.disabled=start===0;
    next.disabled=start+n>=pages.length;
    id("handbook-live").textContent="第 "+indices.map(i=>i+1).join("、")+" 页。"+pages[page].title;
  }
  function move(target,animate=true){
    if(turning||target<0||target>=pages.length)return;
    const n=pageWidth(), current=page;
    const same=Math.floor(current/n)===Math.floor(target/n);
    if(same){page=target;id("handbook-live").textContent=pages[page].title;return;}
    const old=[...spread.children];
    const active=document.activeElement;
    const shift=target>current?"is-forward":"is-back";
    page=target;draw();
    if(active && old.some(node=>node.contains(active)))id("handbook-index").focus();
    if(!animate||reduced.matches||!old.length)return;
    const sheet=el("div",null,"handbook-turn "+shift);
    sheet.inert=true;sheet.setAttribute("aria-hidden","true");
    const prior=shift==="is-forward"?old.at(-1):old[0];
    const now=shift==="is-forward"?spread.children[0]:spread.children[1]??spread.children[0];
    const top=el("div",null,"handbook-face");
    const back=el("div",null,"handbook-face reverse");
    top.append(prior.cloneNode(true));back.append(now.cloneNode(true));sheet.append(top,back);
    if(n>1){
      const under=el("div",null,"handbook-ghost "+shift);
      under.inert=true;under.setAttribute("aria-hidden","true");
      under.append((shift==="is-forward"?old[0]:old.at(-1)).cloneNode(true));spread.append(under);activeAnim.push(under);
    }
    turning=true;
    spread.append(sheet);activeAnim.push(sheet);
    sheet.addEventListener("animationend",clearAnimation,{once:true});
    timer=setTimeout(clearAnimation,690);
  }
  function turn(delta){
    const n=pageWidth(), target=Math.floor(page/n)*n+delta*n;
    move(target);
  }
  id("open-handbook").onclick=()=>{
    if(dialog.open)return;
    draw();dialog.showModal();
    id("handbook-close").focus({preventScroll:true});
  };
  id("handbook-close").onclick=()=>dialog.close();
  dialog.addEventListener("close",()=>{
    clearAnimation();
    id("open-handbook").focus({preventScroll:true});
  });
  previous.onclick=()=>turn(-1);
  next.onclick=()=>turn(1);
  id("handbook-index").onclick=()=>move(1);
  dialog.addEventListener("keydown",event=>{
    if(event.altKey||event.ctrlKey||event.metaKey||event.shiftKey)return;
    const target={ArrowRight:()=>turn(1),ArrowLeft:()=>turn(-1),Home:()=>move(0),End:()=>move(pages.length-1)}[event.key];
    if(target){event.preventDefault();target();}
  });
  narrow.addEventListener("change",()=>{clearAnimation();if(dialog.open)draw();});
  reduced.addEventListener("change",clearAnimation);
  stage.addEventListener("pointerdown",e=>{if(e.pointerType==="touch"&&e.isPrimary)gesture={id:e.pointerId,x:e.clientX,y:e.clientY};});
  stage.addEventListener("pointercancel",()=>{gesture=null;});
  stage.addEventListener("pointerup",e=>{
    if(!gesture||gesture.id!==e.pointerId)return;
    const dx=e.clientX-gesture.x,dy=e.clientY-gesture.y;
    gesture=null;
    if(Math.abs(dx)>=45&&Math.abs(dx)>Math.abs(dy)*1.35){
      suppressClickUntil=performance.now()+500;
      turn(dx<0?1:-1);
    }
  });
  stage.addEventListener("click",e=>{if(suppressClickUntil>performance.now()){e.preventDefault();e.stopPropagation();}},true);
}

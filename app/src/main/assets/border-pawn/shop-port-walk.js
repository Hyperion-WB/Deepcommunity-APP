// Walk position is local to the presentation. Only confirmed visits and choices enter the shared ledger.
const INNER=[
  '~~~~~~~~~',
  '~...#...~',
  '~.#...#.~',
  '~.......~',
  '~~..#...~',
  '~~~~~...~',
];
const OUTER=[
  '~~~~~~~~~~~~~~~~',
  '~...#...~...#..~',
  '~.#...#.~.#....~',
  '~..............~',
  '~~..#...~...#..~',
  '~~~~~...~.#....~',
  '~~~~~..##......~',
  '~~~~~..........~',
  '~~~~~~...##....~',
  '~~~~~~~~~~~~~~~~',
];
const start=[4,3];
export const PORT_STOPS=Object.freeze({
  'rail-yard':[1,1], 'ferry-steps':[7,5], 'print-alley':[7,1], 'high-bazaar':[3,1],
  'outer-cistern':[9,1], 'salt-yard':[14,2], 'outer-spur':[8,8], 'bond-shed':[14,8],
});
const directions={ArrowUp:[0,-1,'向上','↑'],ArrowLeft:[-1,0,'向左','←'],ArrowDown:[0,1,'向下','↓'],ArrowRight:[1,0,'向右','→']};
const same=([x,y],[a,b])=>x===a&&y===b;
const pass=([x,y],terrain)=>terrain[y]?.[x]==='.';
const nameOf=(pos,stops)=>stops.find(s=>PORT_STOPS[s.id]&&same(PORT_STOPS[s.id],pos));
const terrainFor=extended=>extended===false?INNER:OUTER;
export function walkPath(from,to,extended=true){
  const terrain=terrainFor(extended);
  if(!pass(from,terrain)||!pass(to,terrain))return [];
  const queue=[[from,[]]],seen=new Set([from.join(',')]);
  for(const [at,path] of queue){
    if(same(at,to))return path;
    for(const [dx,dy] of Object.values(directions)){
      const next=[at[0]+dx,at[1]+dy], k=next.join(',');
      if(pass(next,terrain)&&!seen.has(k)){seen.add(k);queue.push([next,[...path,next]]);}
    }
  }
  return [];
}
export function renderPortWalk({parent,view,el,button,verify,position,onMove,startOpen,onOpen}){
  if(!view)return;
  const extended=view.chart?.open===true, stops=view.stops??[], terrain=terrainFor(extended);
  let current=pass(position??start,terrain)?position??start:start, goal=null, travel=null;
  const host=el(parent,'details',null,'bp-port-walk');
  host.dataset.chart=String(extended);
  host.open=!!startOpen;host.addEventListener('toggle',()=>onOpen?.(host.open));
  el(host,'summary',extended?'港口地图 · 内港与外堤':'内港地图 · 步行找货');
  const banner=el(host,'div',null,'bp-port-banner');
  el(banner,'p',extended?'两条堤路连起内港、货棚、水塔和栈房。':'从铺门出发，看一眼码头间的路。','bp-kicker');
  const instructions=el(banner,'p','点图上站点或站名可标路线；可以沿路前往，也可以用方向键或方向按钮走。到站后才付费到访。','bp-muted');
  instructions.id='bp-port-controls';
  const grid=el(host,'div',null,'bp-port-grid');
  grid.style.setProperty('--bp-port-cols',String(terrain[0].length));
  grid.tabIndex=0;grid.setAttribute('role','group');grid.setAttribute('aria-label','港口步行地图');grid.setAttribute('aria-describedby',instructions.id);
  const nodes=[], markers=[], legend=[];
  function select(pos,focusMap=false){
    cancelWalk();goal=pos;paint();
    if(focusMap)grid.focus({preventScroll:true});
  }
  for(const [y,line] of terrain.entries()){
    for(const [x,k] of [...line].entries()){
      const pos=[x,y],stop=nameOf(pos,stops);
      const tile=el(grid,'div',null,'bp-port-tile '+({'~':'water','#':'wall','.':'walk'}[k]));
      if(stop){
        const index=stops.indexOf(stop)+1;
        const mark=button(tile,String(index),()=>select(pos,true));
        mark.className='bp-port-marker';mark.setAttribute('aria-label','标出前往'+stop.name+'的路线');
        mark.title=stop.name;
        if(stop.visited)mark.dataset.visited='true';
        markers.push({mark,pos});
      }else if(same(pos,start))el(tile,'span','家','bp-port-home').setAttribute('aria-label','主店');
      nodes.push({tile,pos});
    }
  }
  const stationLabels=el(host,'div',null,'bp-port-legend');
  for(const [i,stop] of stops.entries()){
    const pos=PORT_STOPS[stop.id];
    if(!pos)continue;
    const item=button(stationLabels,(i+1)+' · '+stop.name,()=>select(pos),{focus:'network:legend:'+stop.id});
    item.classList.add('bp-port-waypoint');
    legend.push({mark:item,pos});
  }
  const controls=el(host,'div',null,'bp-port-commands');
  const moves=el(controls,'div',null,'bp-port-moves');
  const actions=el(controls,'div',null,'bp-port-actions');
  const status=el(actions,'p',null,'bp-muted');status.setAttribute('role','status');
  const arrival=el(actions,'div',null,'bp-port-arrival');
  const buttons=Object.fromEntries(Object.entries(directions).map(([key,[, ,label,icon]])=>{
    const b=button(moves,icon,()=>move(key));b.setAttribute('aria-label',label);return [key,b];
  }));
  function cancelWalk(){if(travel!==null){clearTimeout(travel);travel=null;}}
  function walkToGoal(){
    cancelWalk();
    const route=goal?walkPath(current,goal,extended):[];
    if(!route.length)return;
    const reduce=host.ownerDocument.defaultView?.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if(reduce){current=route.at(-1);onMove?.(current);paint();return;}
    function step(){
      if(!host.isConnected||!host.open||!route.length){travel=null;return;}
      current=route.shift();onMove?.(current);
      travel=route.length?setTimeout(step,78):null;paint();
    }
    travel=setTimeout(step,78);paint();
  }
  function paint(){
    const node=nameOf(current,stops), target=goal?nameOf(goal,stops):null;
    const route=goal?walkPath(current,goal,extended):[];
    const active=new Set(route.map(p=>p.join(',')));
    for(const {tile,pos} of nodes){tile.classList.toggle('here',same(pos,current));tile.classList.toggle('route',active.has(pos.join(',')));}
    for(const {mark,pos} of [...markers,...legend])mark.setAttribute('aria-pressed',String(!!goal&&same(pos,goal)));
    const place=node?.name??(same(current,start)?'主店门口':extended&&current[0]>=8?'外堤步道':'内港步行街');
    const line='你在'+place+(target&&route.length?'；到'+target.name+'还有 '+route.length+' 步。':'。');
    status.textContent=line;
    const hadAction=arrival.contains(host.ownerDocument.activeElement);
    arrival.replaceChildren();
    if(target&&route.length){
      const btn=button(arrival,travel!==null?'停止前进':'沿路走到'+target.name,()=>{
        if(travel!==null){cancelWalk();paint();}else walkToGoal();
      },{focus:'network:walk:'+target.id});
      if(hadAction)btn.focus({preventScroll:true});
      if(target.reason&&!target.visited)el(arrival,'p',target.reason,'bp-muted');
    }else if(node){
      const btn=button(arrival,node.visited?'本班已到访':node.disabled?'暂不可到访':'到访 '+node.name+' · '+node.cost+' 银',()=>{
        verify({action:{type:'network_visit',id:node.id},title:'到访 '+node.name,detail:'付 '+node.cost+' 银后，'+(node.hasRouteEvent?'请到走货图下做现场选择。':'可去柜台验货；不会自动买入。'),focusKey:'network:map:'+node.id,anchor:btn});
      },{focus:'network:map:'+node.id,disabled:node.disabled||node.visited,primary:true});
      if(hadAction){if(btn.disabled)grid.focus({preventScroll:true});else btn.focus({preventScroll:true});}
      if(node.visited&&node.hasRouteEvent){
        button(arrival,node.selectedChoice?'查看所选货台':'去作现场选择',()=>{
          const section=host.ownerDocument.getElementById('bp-network-stop-'+node.id);
          section?.focus({preventScroll:true});section?.scrollIntoView({block:'start'});
        },{focus:'network:event:'+node.id});
      }
      if(node.reason&&!node.visited)el(arrival,'p',node.reason,'bp-muted');
    }
    for(const [key,[dx,dy]] of Object.entries(directions))buttons[key].setAttribute('aria-disabled',String(!pass([current[0]+dx,current[1]+dy],terrain)));
  }
  function move(key){
    cancelWalk();
    const [dx,dy]=directions[key], to=[current[0]+dx,current[1]+dy];
    if(!pass(to,terrain)){paint();return;}
    current=to;onMove?.(current);paint();
  }
  host.addEventListener('toggle',()=>{if(!host.open)cancelWalk();else paint();});
  grid.addEventListener('keydown',e=>{
    if(Object.hasOwn(directions,e.key)){e.preventDefault();move(e.key);}
    else if(e.key==='Home'){e.preventDefault();cancelWalk();current=start;goal=null;onMove?.(current);paint();}
  });
  paint();
  return host;
}

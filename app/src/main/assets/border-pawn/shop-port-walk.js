// Optional harbor walk. Position is interface-only; entering a supplier is still an atomic
// network_visit action in the same journal. No visit, cost, or unlock is hidden in movement.
const terrain=[
  '~~~~~~~~~',
  '~...#...~',
  '~.#...#.~',
  '~.......~',
  '~~..#...~',
  '~~~~~...~',
];
const start=[4,3];
const stops={
  'rail-yard':[1,1],
  'ferry-steps':[7,5],
  'print-alley':[7,1],
  'high-bazaar':[3,1],
};
const directions={ArrowUp:[0,-1,'向上'],ArrowLeft:[-1,0,'向左'],ArrowDown:[0,1,'向下'],ArrowRight:[1,0,'向右']};
const same=([x,y],[a,b])=>x===a&&y===b;
const pass=([x,y])=>terrain[y]?.[x]==='.';
const nameOf=(pos,view)=>view.stops.find(s=>stops[s.id]&&same(stops[s.id],pos));
export function walkPath(from,to){
  if(!pass(from)||!pass(to))return [];
  const queue=[[from,[]]],seen=new Set([from.join(',')]);
  for(const [at,path] of queue){
    if(same(at,to))return path;
    for(const [dx,dy] of Object.values(directions)){
      const next=[at[0]+dx,at[1]+dy], k=next.join(',');
      if(pass(next)&&!seen.has(k)){seen.add(k);queue.push([next,[...path,next]]);}
    }
  }
  return [];
}
export function renderPortWalk({parent,view,el,button,verify,position,onMove,startOpen,onOpen}){
  if(!view)return;
  let current=pass(position??start)?position??start:start, goal=null;
  const host=el(parent,'details',null,'bp-port-walk');
  host.open=!!startOpen;host.addEventListener('toggle',()=>onOpen?.(host.open));
  el(host,'summary','港口地图 · 用方向键或方向按钮走路');
  const instructions=el(host,'p','路上走动不花钱；到站后才可确认到访。也可直接用下面的货单列表。','bp-muted');
  instructions.id='bp-port-controls';
  const grid=el(host,'div',null,'bp-port-grid');
  grid.tabIndex=0;grid.setAttribute('role','group');grid.setAttribute('aria-label','港口步行地图');grid.setAttribute('aria-describedby',instructions.id);
  const nodes=[];
  for(const [y,line] of terrain.entries()){
    for(const [x,k] of [...line].entries()){
      const pos=[x,y],stop=nameOf(pos,view);
      const tile=el(grid,'div',null,'bp-port-tile '+({'~':'water','#':'wall','.':'walk'}[k]));
      if(stop){
        const mark=button(tile,stop.name,()=>{goal=pos;paint();grid.focus({preventScroll:true});});
        mark.className='bp-port-marker';mark.setAttribute('aria-label','标出前往'+stop.name+'的路线');
        if(stop.visited)mark.dataset.visited='true';
      }else if(same(pos,start))el(tile,'span','主店','bp-port-home');
      nodes.push({tile,pos});
    }
  }
  const controls=el(host,'div',null,'bp-port-commands');
  const moves=el(controls,'div',null,'bp-port-moves');
  const actions=el(controls,'div',null,'bp-port-actions');
  const status=el(actions,'p',null,'bp-muted');status.setAttribute('role','status');
  const arrival=el(actions,'div');
  const buttons=Object.fromEntries(Object.entries(directions).map(([key,[, ,label]])=>[key,button(moves,label,()=>move(key))]));
  function paint(){
    const node=nameOf(current,view), target=goal?nameOf(goal,view):null;
    const route=goal?walkPath(current,goal):[];
    for(const {tile,pos} of nodes){tile.classList.toggle('here',same(pos,current));tile.classList.toggle('route',route.some(p=>same(p,pos)));}
    const place=node?.name??(same(current,start)?'主店门口':'步行街');
    status.textContent='你在'+place+(target&&!same(current,goal)?'；到'+target.name+'还有 '+route.length+' 步。':'。');
    arrival.replaceChildren();
    if(node){
      button(arrival,node.visited?'本班已到访':node.disabled?'暂不可到访':'确认到访 · '+node.cost+' 银',e=>{
        verify({action:{type:'network_visit',id:node.id},title:'到访 '+node.name,detail:'付 '+node.cost+' 银拿货单，不会自动买入。',focusKey:'network:map:'+node.id,anchor:e?.currentTarget});
      },{focus:'network:map:'+node.id,disabled:node.disabled||node.visited,primary:true});
      if(node.reason&&!node.visited)el(arrival,'p',node.reason,'bp-muted');
    }
    for(const [key,[dx,dy]] of Object.entries(directions))buttons[key].setAttribute('aria-disabled',String(!pass([current[0]+dx,current[1]+dy])));
  }
  function move(key){
    const [dx,dy]=directions[key], to=[current[0]+dx,current[1]+dy];
    if(!pass(to))return;
    current=to;onMove?.(current);paint();
  }
  grid.addEventListener('keydown',e=>{if(Object.hasOwn(directions,e.key)){e.preventDefault();move(e.key);}});
  paint();
  return host;
}

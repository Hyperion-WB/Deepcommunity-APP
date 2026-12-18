// Level modifications are declared as puzzle topology, then run through the same engine.
// The visible fixtures change; no privileged operations or story-based success bypass.
import { DIRECTIONS, MACHINES, runSimulation } from './engine.js';
const dx=[1,0,-1,0],dy=[0,1,0,-1];
const key=(x,y)=>`${x},${y}`;
const shift=(p,d,n=1)=>({x:p.x+dx[d]*n,y:p.y+dy[d]*n});
const at=(p,type,dir,extra={})=>({...p,type,dir:DIRECTIONS[dir],...extra});
const has=(list,p)=>list.some(v=>v.x===p.x&&v.y===p.y);
const budget=(solution,left=2)=>solution.reduce((n,c)=>n+MACHINES[c.type].cost,0)+left;

function legal(witness) {
  return runSimulation(witness.level,witness.solution).success;
}

// Move a receiving bay around a fixed obstacle, preserving route direction and branch
// isolation. A wall at the old approach’s right/left neighbour makes a 1-turn shortcut
// impossible. We maintain the goal types, source schedule and every other receiving bay.
export function detachBay(witness,salt,index=0) {
  const {level,solution}=witness, bays=level.fixtures.filter(f=>f.type==='sink');
  const bay=bays[index%bays.length];
  if (!bay) return witness;
  const pred=solution.find(p=>{
    const next=shift(p,DIRECTIONS.indexOf(p.dir));
    return key(next.x,next.y)===key(bay.x,bay.y);
  });
  if (!pred) return witness;
  const forward=DIRECTIONS.indexOf(pred.dir);
  const nearby=[(forward+1)%4,(forward+3)%4];
  if(salt%2)nearby.reverse();
  const edge=(p)=>p.x<0||p.y<0||p.x>=level.width||p.y>=level.height;
  const taken=p=>edge(p)||has(level.fixtures,p)||has(solution,p);
  for(const sideways of nearby) {
    for(const bend of salt%3===0?[3,2]:[2,3]) {
      const to=shift(bay,sideways,bend);
      const exit=shift(to,forward);
      const path=Array.from({length:bend},(_,i)=>shift(bay,sideways,i+1));
      if(taken(exit)||path.some(taken))continue;
      const newSolution=[...solution,at({x:bay.x,y:bay.y},'turn',sideways),
        ...path.map((p,i)=>at(p,i===path.length-1?'turn':'belt',i===path.length-1?forward:sideways))];
      const obstacle=shift(bay,forward);
      const fixtures=level.fixtures.filter(q=>q!==bay);
      if(!taken(obstacle))fixtures.push(at(obstacle,'wall',0));
      fixtures.push({...bay,...exit,dir:DIRECTIONS[forward]});
      const candidate={level:{...level,fixtures,budget:budget(newSolution,2+(salt%3)),
        ticks:Math.min(360,level.ticks+bend*2)},solution:newSolution};
      if(legal(candidate))return candidate;
    }
  }
  return witness;
}

// A sealed terminal must handle two product grades. Raw parts need repair and check;
// cleaned, already-repaired stock shares one check line. The cabinet walls prevent a
// short-circuit straight from a feeder to the box, and all machinery is free equipment.
function dualGrade(id,kind,n) {
  const fixed='fixed.'+kind, broken='broken.'+kind, checked='checked.'+kind,
    alt='broken.'+kind+'-alt', boxed='boxed.'+kind+'-alt';
  const create=(x,y,type,d=0,rest={})=>at({x,y},type,d,rest);
  const fixtures=[
    create(0,1,'source',0,{items:Array(n).fill(broken),interval:3}),
    create(0,3,'source',0,{items:Array(n).fill(fixed),startTick:2,interval:4}),
    create(0,5,'source',0,{items:Array(n).fill(alt),startTick:4,interval:4}),
    create(8,2,'sink',0,{accept:[checked],min:n*2}),create(7,5,'sink',0,{accept:[boxed],min:n}),
    create(3,1,'wall'),create(3,3,'wall'),create(5,3,'wall'),create(7,3,'wall'),create(4,4,'wall'),
  ];
  const solution=[
    create(1,1,'repair',1),create(1,2,'merge'),create(1,3,'turn',3),
    create(2,2,'test'),create(3,2,'belt'),create(4,2,'belt'),create(5,2,'belt'),
    create(6,2,'belt'),create(7,2,'belt'),create(1,5,'repair'),create(2,5,'test'),
    create(3,5,'packer'),create(4,5,'belt'),create(5,5,'belt'),create(6,5,'belt'),
  ];
  const level={id,width:10,height:7,fixtures,goals:{[checked]:n*2,[boxed]:n},
    allowed:['repair','test','belt','turn','merge','packer','buffer'],power:7,ticks:165,
    machineLimits:{test:2,repair:2,packer:1},budget:budget(solution,1)};
  return {level,solution};
}

// Dirty old stock is cleaned, repaired, checked, then distributed to matching doors.
// Arrival is staggered, but no real-world waiting or periodic lock.
function washToTwo(id,kind,n) {
  const dirty='dirty.'+kind, checked='checked.'+kind,
    quotaA=Math.ceil((n+1)/2),quotaB=Math.floor((n+1)/2);
  const create=(x,y,type,d=0,rest={})=>at({x,y},type,d,rest);
  const fixtures=[
    create(0,2,'source',0,{items:Array(quotaA+quotaB).fill(dirty),interval:3}),
    create(8,2,'sink',0,{accept:[checked],min:quotaA}),
    create(8,5,'sink',0,{accept:[checked],min:quotaB}),
    create(6,3,'wall'),create(6,4,'wall'),create(7,3,'wall'),
    create(4,4,'wall'),create(3,4,'wall'),create(2,1,'wall'),
  ];
  const solution=[
    create(1,2,'cleaner'),create(2,2,'repair'),create(3,2,'test'),
    create(4,2,'belt'),create(5,2,'splitter'),create(6,2,'belt'),create(7,2,'belt'),
    create(5,3,'belt',1),create(5,4,'belt',1),create(5,5,'turn'),
    create(6,5,'belt'),create(7,5,'belt'),
  ];
  const level={id,width:10,height:7,fixtures,goals:{[checked]:quotaA+quotaB},
    allowed:['cleaner','repair','test','belt','turn','splitter','buffer'],
    machineLimits:{cleaner:1,repair:1,test:1,splitter:1},power:4,ticks:130,budget:budget(solution)};
  return {level,solution};
}

// Three explicit late-campaign order designs instead of bumping token count on the same board.
const authored={
  'story-handover':washToTwo,
  'story-rain-sign':washToTwo,
  'story-lights-on':dualGrade,
  'challenge-street-coop':dualGrade,
};
export function deepenOrder(witness,{id,chapter,optional,variant,kind,count,archetype}) {
  if (Object.hasOwn(authored,id)) {
    const advanced=authored[id](id,kind,count);
    if(!legal(advanced))throw new Error('无解的手工关卡: '+id);
    return advanced;
  }
  if (archetype==='clean'||(chapter<2&&!optional)) return witness;
  const a=detachBay(witness,variant+chapter);
  return chapter>=4 && (variant%3===0 || optional) ? detachBay(a,variant+chapter+1,1) : a;
}


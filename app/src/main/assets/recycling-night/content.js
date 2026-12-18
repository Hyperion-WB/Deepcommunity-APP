import { buildLevel, runSimulation, MACHINES } from './engine.js';
import { chapterData, mainData, sideData, challengeData, itemData } from './campaign-data.js';
import { deepenOrder } from './campaign-puzzles.js';

export const ITEM_NAMES = Object.freeze({ ...itemData });

function cleaningLevel({id,kind,count,variant}) {
  const width=10, height=7, rise=variant%2===0?1:2;
  const secondRow=2+rise;
  const allowed=['belt','turn','cleaner','repair','test'];
  const at=(x,y,type,dir='e',extra={})=>({x,y,type,dir,...extra});
  const dirty='dirty.'+kind, checked='checked.'+kind;
  const fixtures=[
    at(0,2,'source','e',{items:Array(count).fill(dirty),interval:3}),
    at(8,secondRow,'sink','e',{accept:[checked]}),
    ...[4,5,6].map(x=>at(x,2,'wall')),
    ...[4,5,6].flatMap(x=>Array.from({length:rise-1},(_,i)=>at(x,3+i,'wall'))),
    at(3,secondRow+1,'wall'),at(2,secondRow,'wall'),at(6,secondRow+1,'wall'),
  ];
  const solution=[
    at(1,2,'cleaner'),at(2,2,'repair'),at(3,2,'turn','s'),
    ...Array.from({length:rise-1},(_,i)=>at(3,3+i,'belt','s')),
    at(3,secondRow,'turn'),at(4,secondRow,'belt'),at(5,secondRow,'test'),
    at(6,secondRow,'belt'),at(7,secondRow,'belt'),
  ];
  const flip=(c)=>variant%3===0?{...c,x:width-1-c.x,y:height-1-c.y,dir:({e:'w',s:'n',w:'e',n:'s'})[c.dir]}:c;
  return {
    level:{id,width,height,fixtures:fixtures.map(flip),allowed,goals:{[checked]:count},ticks:100,power:4,
      budget:solution.reduce((sum,c)=>sum+MACHINES[c.type].cost,0)+1},
    solution:solution.map(flip),
  };
}
const unique = new Set();
function makeOrder(row, chapter, optional, variant, challengeTag) {
  const [slug,client,title,brief,ending,hint,minutes,archetype,kind,count] = row;
  if (unique.has(slug)) throw new Error('Duplicate campaign ID: '+slug);
  unique.add(slug);
  const id = challengeTag ? 'challenge-'+slug : (optional?'side-':'story-')+slug;
  const basic=(archetype==='clean'?cleaningLevel:buildLevel)({id,archetype,kind,count,variant});
  const {level,solution}=deepenOrder(basic,{id,chapter,optional,variant,kind,count,archetype});
  return Object.freeze({
    id, chapter, optional, title, client, brief, ending, hint, minutes,
    archetype, itemName:ITEM_NAMES[kind], ...(challengeTag?{challengeTag}:{}), level, solution,
  });
}

export const ORDERS = Object.freeze(mainData.flatMap((rows,i) => [
  ...rows.map((row,j) => makeOrder(row,i+1,false,3*i+5*j)),
  ...sideData[i].map((row,j) => makeOrder(row,i+1,true,5*i+7*j+11)),
]));

export const CHAPTERS = Object.freeze(chapterData.map(([id,title,brief,ending]) => {
  const orders = ORDERS.filter(o=>o.chapter === id);
  const main = orders.filter(o=>!o.optional);
  const side = orders.filter(o=>o.optional);
  return Object.freeze({
    id, title, brief, ending,
    minutes:main.reduce((n,o)=>n+o.minutes,0),
    sideMinutes:side.reduce((n,o)=>n+o.minutes,0),
    orderIds:main.map(o=>o.id), sideIds:side.map(o=>o.id),
  });
}));
export const CHALLENGES = Object.freeze(challengeData.map(([slug,chapter,...rest],i) => {
  const tag=rest.pop();
  return makeOrder([slug,...rest],chapter,true,31+i*13,tag);
}));

// Test entry point: seeds are references, never used to credit player saves.
// Timings are design targets only, not playtest results or minimum run times.
export function auditCampaign() {
  const orders = [...ORDERS,...CHALLENGES];
  return orders.map(order => {
    const result = runSimulation(order.level,order.solution);
    return {id:order.id,success:result.success,result};
  });
}


// The journal records committed coordinates, never pointer movement or estimates from the UI.
export const SHELF_KEYS=Object.freeze({
  shelf_place:['lotId','x','y','rotated'],shelf_sort:[],
  shelf_batch_unlist:['lotIds'],shelf_batch_arrange:['lotIds'],shelf_batch_undo:[],
});
const delicate=new Set(['stock-tea-kettle','stock-cushion-lamp','stock-handcart','stock-blanket-box','stock-valve-dial']);
export function shelfFootprint(item) {
  if(delicate.has(item?.id))return {width:2,height:2};
  if(item?.category==='archive')return {width:2,height:1};
  if(item?.category==='parts')return {width:1,height:2};
  return {width:1,height:1};
}
export const shelfBounds=s=>({width:s.unlocked.includes('expansion')?6:5,height:3});
const size=(it,rotated)=>({w:rotated?it.height:it.width,h:rotated?it.width:it.height});
export function canFitShelf(board,it,pos,placements=board.placements) {
  if(!it||!pos||!Number.isInteger(pos.x)||!Number.isInteger(pos.y)||typeof pos.rotated!=='boolean'||pos.x<0||pos.y<0)return false;
  const {w,h}=size(it,pos.rotated);
  if(pos.x+w>board.width||pos.y+h>board.height)return false;
  return !board.items.some(row=>{
    const p=placements[row.lotId];
    if(row.lotId===it.lotId||!p)return false;
    const q=size(row,p.rotated);
    return pos.x<p.x+q.w&&pos.x+w>p.x&&pos.y<p.y+q.h&&pos.y+h>p.y;
  });
}
function fitFirst(board,it) {
  for(const rotated of it.width===it.height?[false]:[false,true])
    for(let y=0;y<board.height;y++)for(let x=0;x<board.width;x++){
      const pos={x,y,rotated};if(canFitShelf(board,it,pos))return pos;
    }
  return null;
}
export function shelfView(s,data) {
  const eligible=s.stock.filter(l=>!l.branchId&&!l.inWorkshop&&!l.sealed);
  const index=new Map(data.items.map(it=>[it.id,it]));
  const items=eligible.map(l=>({lotId:l.id,listed:l.listed,...shelfFootprint(index.get(l.itemId))}));
  const board={...shelfBounds(s),displayLimit:s.unlocked.includes('expansion')?3:2,placements:{},items,
    canSort:s.stock.some(l=>l.shelfPosition),canUndoBatch:canUndoBatch(s),
  };
  for(const it of items) {
    if(!it.listed)continue;
    const p=eligible.find(row=>row.id===it.lotId)?.shelfPosition;
    if(canFitShelf(board,it,p))board.placements[it.lotId]=p;
  }
  for(const it of items) {
    if(!it.listed||board.placements[it.lotId])continue;
    const p=fitFirst(board,it);
    if(p)board.placements[it.lotId]=p;
  }
  return board;
}
export function shelfFirstFor(board,id){
  const it=board.items.find(it=>it.lotId===id);
  return it?fitFirst(board,it):null;
}
const canUndoBatch=s=>s.shelfBatchUndo?.revision===s.revision&&s.shelfBatchUndo?.day===s.day;
const samePosition=(a,b)=>Boolean(a&&b&&a.x===b.x&&a.y===b.y&&a.rotated===b.rotated);

// Keep unselected footprints anchored, including implicit positions from older saves.
// Try each legal placement before rejecting the group; the display cap bounds the search.
function packSelection(board,rows,placements) {
  if(!rows.length)return placements;
  const [it,...remaining]=rows;
  for(let y=0;y<board.height;y++)for(let x=0;x<board.width;x++)
    for(const rotated of it.width===it.height?[false]:[false,true]){
      const pos={x,y,rotated};
      if(!canFitShelf(board,it,pos,placements))continue;
      const result=packSelection(board,remaining,{...placements,[it.lotId]:pos});
      if(result)return result;
    }
  return null;
}

function applyShelfBatch({s,data,action,act,track,reject}){
  if(action.type==='shelf_batch_undo'){
    if(!canUndoBatch(s))return reject(s,'只能撤销刚完成的批量整理。');
    const {stock,history,marked}=s.shelfBatchUndo;
    // A consignment slot earned its display age before this immediate, reversible move.
    // Restore it before the normal route reconciliation reads the restored stock.
    return track(s,data,act,'已恢复批量操作前的陈列和标价。',{stock,history,shelfBatchUndo:null,
      ...(marked&&s.route?{route:{...s.route,marked}}:{})});
  }
  const board=shelfView(s,data),selected=new Set(action.lotIds);
  const rows=board.items.filter(it=>selected.has(it.lotId)&&it.listed);
  if(!selected.size||rows.length!==selected.size||action.lotIds.length!==selected.size)return reject(s,'有货物已不在主店货架上；没有改动任何一件。');
  const undo={revision:s.revision+1,day:s.day,stock:s.stock,history:s.history,
    ...(s.route?.marked?{marked:s.route.marked}:{})};
  const fixed=Object.fromEntries(Object.entries(board.placements).filter(([key])=>!selected.has(key)));
  if(action.type==='shelf_batch_unlist'){
    const held=s.stock.filter(l=>selected.has(l.id)).map(l=>({day:s.day,itemId:l.itemId,stockId:l.id,outcome:'held',amount:0}));
    return track(s,data,act,'已把 '+held.length+' 件货移回后架，未出售。',{
      stock:s.stock.map(l=>selected.has(l.id)?{...l,listed:false,price:0,held:true,shelfPosition:null}:
        fixed[l.id]&&!samePosition(fixed[l.id],l.shelfPosition)?{...l,shelfPosition:fixed[l.id]}:l),
      history:[...s.history,...held].slice(-144),shelfBatchUndo:undo,
    });
  }
  if(rows.length<2)return reject(s,'请选至少两件已挂牌货物。');
  rows.sort((a,b)=>b.width*b.height-a.width*a.height||
    (a.lotId<b.lotId?-1:a.lotId>b.lotId?1:0));
  const arranged=packSelection(board,rows,fixed);
  if(!arranged)return reject(s,'空位不足；没有改动任何一件。');
  if(rows.every(l=>samePosition(board.placements[l.lotId],arranged[l.lotId])))return reject(s,'所选旧物已紧凑摆放。');
  return track(s,data,act,'已合并整理 '+rows.length+' 件货，未改变标价或其他物件的位置。',{
    stock:s.stock.map(l=>arranged[l.id]&&!samePosition(arranged[l.id],l.shelfPosition)?{...l,shelfPosition:arranged[l.id]}:l),
    shelfBatchUndo:undo,
  });
}
export function applyShelf({state:s,data,action,act,track,reject,estimate,displayCapacity}) {
  if(action.type.startsWith('shelf_batch_'))return applyShelfBatch({s,data,action,act,track,reject});
  if(action.type==='shelf_sort'){
    if(!s.stock.some(l=>l.shelfPosition))return reject(s,'货架已经是默认排列。');
    return track(s,data,act,'已重新整理陈列；未改标价、库存或买家。',{
      stock:s.stock.map(l=>l.shelfPosition?{...l,shelfPosition:null}:l),
    });
  }
  const row=s.stock.find(l=>l.id===action.lotId), board=shelfView(s,data);
  const it=board.items.find(l=>l.lotId===action.lotId);
  if(!row||!it)return reject(s,'只有主店未封存、未整备的货品能上架。');
  if(!row.listed&&s.stock.filter(l=>l.listed).length>=displayCapacity)return reject(s,'展示件数已满，先撤下一件货。');
  const pos={x:action.x,y:action.y,rotated:it.width===it.height?false:action.rotated};
  if(!canFitShelf(board,it,pos))return reject(s,'这里放不下：请避开其他货物或旋转后再放。');
  const old=board.placements[row.id];
  if(row.listed&&old?.x===pos.x&&old?.y===pos.y&&old?.rotated===pos.rotated)return reject(s,'货品已经在这个位置。');
  const price=row.listed?row.price:estimate(row);
  return track(s,data,act,row.listed?'陈列已移动，原标价不变。':'已上架并按参考价标记 '+price+' 银，尚未成交。',{
    stock:s.stock.map(l=>l===row?{...l,listed:true,price,shelfPosition:pos}:
      l.listed&&board.placements[l.id]?{...l,shelfPosition:board.placements[l.id]}:l),
  });
}

// Presentation and input only. The ledger independently checks ownership and footprints.
const list = value => Array.isArray(value) ? value : [];
const finiteInt = Number.isInteger;
const bounds = (x, min, max) => Math.max(min, Math.min(x, max));
const same = (a, b) => Boolean(a && b && a.x === b.x && a.y === b.y && a.rotated === b.rotated);
const artSlots = {watch:0,radio:1,beacon:2,logbook:3,lens:4,battery:5,key:6,tin:7,map:8,token:9,musicbox:10,compass:11,lamp:2,relay:5,ticket:3,glass:4,sensor:11,badge:9};
const propSlots = {'stock-fizz-frog':1,'stock-muted-block':2,'stock-short-meeting':9,'stock-empty-refill':10,'stock-slow-bell':11,'stock-paper-fern':6};

export function renderShelfBoard({doc,parent,view,perform,el,button,artFor} = {}) {
  const model = view?.shelf;
  if (!doc || !parent || !model) return null;
  const width = model.width, height = model.height;
  if (!finiteInt(width) || width < 1 || width > 10 || !finiteInt(height) || height < 1 || height > 10) return null;
  const compact = doc.body.dataset.mode === 'text';
  const active = view.phase === 'open' && typeof perform === 'function';
  const stock = new Map(list(view.stock).map(item=>[item.id,item]));
  const lots = new Map();
  for (const item of list(model.items)) {
    const source = stock.get(item?.lotId);
    if (!source || source.branchId || source.inWorkshop || source.sealed) continue;
    const {width:w,height:h} = item;
    if (!finiteInt(w)||!finiteInt(h)||w<1||h<1||w>10||h>10) continue;
    const entry = {id:item.lotId,name:source.name || '未命名货物',w,h,listed:item.listed ?? source.listed,source};
    if (typeof entry.id === 'string') lots.set(entry.id,entry);
  }
  const placed = new Map();
  for (const lot of lots.values()) {
    const p = model.placements && Object.hasOwn(model.placements,lot.id) ? model.placements[lot.id] : null;
    if (!finiteInt(p?.x) || !finiteInt(p?.y) || p.x<0 || p.y<0 || p.x>=width || p.y>=height) continue;
    const pos={x:p.x,y:p.y,rotated:p.rotated===true};
    const w=pos.rotated?lot.h:lot.w,h=pos.rotated?lot.w:lot.h;
    if (pos.x+w<=width && pos.y+h<=height) placed.set(lot.id,pos);
  }
  const panel = el(parent,'section',null,'bp-panel bps-panel');
  el(panel,'p','在库 · 布置','bp-kicker');
  el(panel,'h3','货架摆放');
  const info = el(panel,'p',compact ? '选货物、行和列来摆放。未挂牌货物会按估价挂牌，已挂牌的货品移动时不改原价。' :
    '拖货物到货架，或选货再点格子。首次摆放会按估价挂牌，只移动不改原价；摆放不会自动成交。','bp-muted');
  if (active && !compact) el(panel,'p','键盘：选货后用方向键找位置，Enter 放下，R 旋转，Esc 取消。','bps-keys');
  if (!active) el(panel,'p','当前只可查看摆放位置。','bps-keys');
  const shown=finiteInt(view.displayed)?view.displayed:[...lots.values()].filter(lot=>lot.listed).length;
  const limit=finiteInt(view.displayLimit)?view.displayLimit:null;
  if(limit!==null) el(panel,'p','已挂牌 '+shown+' / '+limit+' 件；其余库存仍可在下方管理。','bps-keys');
  const status = el(panel,'p','','bps-status');
  status.role='status';
  status.setAttribute('aria-live','polite');
  status.setAttribute('aria-atomic','true');
  if (!lots.size) {
    status.textContent='现在没有可摆放的主店货物。';
    return panel;
  }

  let selection=null, drag=null, suppressed=null, cols, rows;
  let cellX=0,cellY=0;
  const lotButtons=[];
  const allCells=[];
  const footprint=(item,rotation)=>rotation?[item.h,item.w]:[item.w,item.h];
  const conflict=(lot,x,y,rotated)=>{
    const [w,h]=footprint(lot,rotated);
    if (!lot.listed && limit!==null && shown>=limit) return '挂牌已满，先撤下一件已挂牌货物';
    if (x<0||y<0||x+w>width||y+h>height) return '超出货架边缘';
    for (const [id,p] of placed) {
      if (id===lot.id) continue;
      const [pw,ph]=footprint(lots.get(id),p.rotated);
      if (x<p.x+pw&&x+w>p.x&&y<p.y+ph&&y+h>p.y) return '和「'+lots.get(id).name+'」的位置重叠';
    }
    return '';
  };
  const at=(x,y)=>'第 '+(y+1)+' 行、第 '+(x+1)+' 列';
  const note=(text,bad=false)=>{
    if (status.textContent!==text) status.textContent=text;
    status.classList.toggle('is-blocked',bad);
  };
  const position=(node,p,w,h)=>{
    node.style.setProperty('--p-x',100*p.x/width+'%');
    node.style.setProperty('--p-y',100*p.y/height+'%');
    node.style.setProperty('--p-w',100*w/width+'%');
    node.style.setProperty('--p-h',100*h/height+'%');
  };
  const board = compact ? null : el(panel,'div',null,'bps-board');
  if (board) {
    board.style.setProperty('--bps-width',String(width));
    board.style.setProperty('--bps-height',String(height));
    board.setAttribute('role','group');
    board.setAttribute('aria-label','货架定位格，'+height+' 行 '+width+' 列');
    info.id='shelf-board-instructions';
    board.setAttribute('aria-describedby',info.id);
  }
  const grid = board && el(board,'div',null,'bps-cells');
  const tiles = board && el(board,'div',null,'bps-tiles');
  const ghost = board && el(board,'div',null,'bps-ghost');
  if (ghost) ghost.setAttribute('aria-hidden','true');

  function focusCell(x,y,focus=false) {
    cellX=bounds(x,0,width-1);cellY=bounds(y,0,height-1);
    for (const c of allCells) c.node.tabIndex=c.x===cellX&&c.y===cellY?0:-1;
    if (focus) allCells[cellY*width+cellX]?.node.focus({preventScroll:true});
  }
  function preview(x,y) {
    if (!selection) return '';
    const {lot,rotated}=selection;
    const bad=conflict(lot,x,y,rotated);
    const [w,h]=footprint(lot,rotated);
    save.disabled=Boolean(bad);
    if (ghost) {
      position(ghost,{x,y},w,h);
      ghost.classList.add('is-visible');
      ghost.classList.toggle('is-blocked',Boolean(bad));
    }
    note(lot.name+' · '+at(x,y)+' · '+w+'×'+h+(bad?' · '+bad:' · 可放置'),Boolean(bad));
    return bad;
  }
  function choose(id,focus=false) {
    const lot=lots.get(id);
    if (!active || !lot) return;
    const p=placed.get(id);
    selection={lot,rotated:p?.rotated??false};
    for (const {node,id:key} of lotButtons) node.setAttribute('aria-pressed',String(key===id));
    focusCell(p?.x??0,p?.y??0,focus);
    if (cols && rows) { cols.value=String(cellX);rows.value=String(cellY); }
    rotate.disabled=lot.w===lot.h;
    save.disabled=false;
    cancel.disabled=false;
    preview(cellX,cellY);
  }
  function stop(message='已取消；原位置没有改变。') {
    selection=null;
    for (const {node} of lotButtons) node.setAttribute('aria-pressed','false');
    ghost?.classList.remove('is-visible','is-blocked');
    rotate.disabled=save.disabled=cancel.disabled=true;
    note(message);
  }
  function flip() {
    if (!selection || !active) return;
    if (selection.lot.w===selection.lot.h) {
      note('「'+selection.lot.name+'」的长宽相同，不需要旋转。');
      return;
    }
    selection.rotated=!selection.rotated;
    preview(cellX,cellY);
  }
  function place(x=cellX,y=cellY) {
    if (!active || !selection) return;
    if (preview(x,y)) return;
    const {lot,rotated}=selection;
    const pos={x,y,rotated};
    if (same(placed.get(lot.id),pos)) { note('「'+lot.name+'」已经在这里。');return; }
    perform({type:'shelf_place',lotId:lot.id,x,y,rotated},'shelf:lot:'+lot.id);
  }
  function point(event) {
    const rect=board.getBoundingClientRect();
    const x=(event.clientX-rect.left)/rect.width,y=(event.clientY-rect.top)/rect.height;
    if (x<0||x>=1||y<0||y>=1) return null;
    return {x:Math.floor(x*width)-(drag?.dx??0),y:Math.floor(y*height)-(drag?.dy??0)};
  }
  function pointer(node,lot,fromBoard) {
    if (!board || !active) return;
    node.classList.add('bps-draggable');
    node.addEventListener('pointerdown',e=>{
      if (drag || e.button!==0 || !e.isPrimary) return;
      suppressed=null;
      const rect=node.getBoundingClientRect();
      const prior=placed.get(lot.id);
      const [w,h]=footprint(lot,prior?.rotated??false);
      drag={id:e.pointerId,node,lot,startX:e.clientX,startY:e.clientY,moved:false,dx:fromBoard?bounds(Math.floor((e.clientX-rect.left)*w/rect.width),0,w-1):0,dy:fromBoard?bounds(Math.floor((e.clientY-rect.top)*h/rect.height),0,h-1):0};
      try{node.setPointerCapture(e.pointerId);}catch{}
    });
    node.addEventListener('pointermove',e=>{
      if (drag?.node!==node || drag.id!==e.pointerId) return;
      if (!drag.moved) {
        if (Math.hypot(e.clientX-drag.startX,e.clientY-drag.startY)<6) return;
        drag.moved=true;
        choose(lot.id);
        board.classList.add('is-dragging');
      }
      const p=point(e);
      if (!p) {
        ghost.classList.remove('is-visible');
        note('把「'+lot.name+'」拖回货架内。',true);
      } else {
        // Keep the exact pointer anchor for overlap/boundary feedback, even when invalid.
        cellX=p.x;cellY=p.y;
        preview(p.x,p.y);
      }
    });
    node.addEventListener('pointerup',e=>{
      if (drag?.node!==node || drag.id!==e.pointerId) return;
      const moved=drag.moved,p=point(e);
      drag=null;
      if (!moved) return;
      suppressed=node;
      board.classList.remove('is-dragging');
      if (p) place(p.x,p.y);
      else stop('没有在货架内松开，原位置不变。');
    });
    const abort=e=>{
      if (drag?.node!==node || drag.id!==e.pointerId) return;
      const moved=drag.moved;drag=null;
      board.classList.remove('is-dragging');
      if (moved) stop();
    };
    node.addEventListener('pointercancel',abort);
    node.addEventListener('lostpointercapture',abort);
  }

  if (grid) for (let y=0;y<height;y++) for (let x=0;x<width;x++) {
    const node=button(grid,String(y*width+x+1),()=>{
      focusCell(x,y);
      if (selection) place();
      else note('先选一件货，再点 '+at(x,y)+'。');
    },{nav:true,focus:'shelf:cell:'+x+':'+y});
    node.className='bps-cell';
    node.tabIndex=x===0&&y===0?0:-1;
    node.setAttribute('aria-label',at(x,y));
    node.addEventListener('focus',()=>{
      if (drag?.moved) return;
      focusCell(x,y);
      if (selection) preview(x,y);
    });
    allCells.push({node,x,y});
  }

  function addLot(host,lot,p=null) {
    const current=p??(compact?placed.get(lot.id):null);
    const [w,h]=footprint(lot,current?.rotated??false);
    let node;
    node=button(host,'',event=>{
      if (suppressed===node && event?.detail!==0) { suppressed=null;return; }
      choose(lot.id,Boolean(event && event.detail===0 && !compact));
    },{disabled:!active,focus:'shelf:lot:'+lot.id});
    node.className=(p?'bps-tile':'bps-tray-lot')+' bp-btn';
    node.setAttribute('aria-pressed','false');
    node.setAttribute('aria-label','选择 '+lot.name+'，'+(current?at(current.x,current.y)+'，':'未摆放，')+w+'×'+h);
    if (!compact) {
      if (typeof artFor === 'function') artFor(node,lot.source);
      else {
        const prop=Object.hasOwn(propSlots,lot.source.itemId);
        const ix=prop?propSlots[lot.source.itemId]:artSlots[lot.source.art];
        const ball=lot.source.itemId==='stock-overalls-ball';
        if (finiteInt(ix)||ball) {
          const icon=el(node,'span',null,'bp-item-art'+(ball?' bp-ball-art':prop?' bp-prop-art':''));
          icon.setAttribute('aria-hidden','true');
          if (!ball) icon.style.backgroundPosition=(ix%4*100/3)+'% '+(Math.floor(ix/4)*50)+'%';
        }
      }
    }
    el(node,'span',lot.name,'bps-lot-name');
    if (!p) el(node,'small',(current?at(current.x,current.y)+' · ':'')+w+'×'+h+(lot.listed?' · 已挂牌':''),'bps-footprint');
    lotButtons.push({node,id:lot.id});
    if (p) position(node,p,w,h);
    pointer(node,lot,Boolean(p));
  }
  for (const [id,p] of placed) if (tiles) addLot(tiles,lots.get(id),p);
  const tray=el(panel,'div',null,'bps-tray');
  el(tray,'h4',compact?'可摆放货物':'待摆放的货物');
  const waiting=el(tray,'div',null,'bps-tray-items');
  for (const lot of lots.values()) if (compact || !placed.has(lot.id)) addLot(waiting,lot);
  if (!waiting.childElementCount) el(waiting,'p','货物都已上架；也可以拖动调整。','bp-muted');

  const controls=el(panel,'div',null,'bps-tools');
  if (compact) {
    const picker = (title,n)=>{
      const label=el(controls,'label',title,'bps-picker');
      const select=el(label,'select');
      select.setAttribute('aria-label',title);
      for(let i=0;i<n;i++) el(select,'option',String(i+1)).value=String(i);
      select.disabled=!active;
      select.addEventListener('change',()=>{
        focusCell(Number(cols.value),Number(rows.value));
        if (selection) preview(cellX,cellY);
      });
      return select;
    };
    rows=picker('行',height);cols=picker('列',width);
  }
  const rotate=button(controls,'旋转 90°',flip,{disabled:true});
  const save=button(controls,compact?'放到这里':'放到当前格',()=>{
    if (compact) { focusCell(Number(cols.value),Number(rows.value));place(cellX,cellY); }
    else place();
  },{disabled:true});
  const cancel=button(controls,'取消选货',()=>stop(),{disabled:true});
  if (model.canSort) button(controls,'整理货架',()=>perform({type:'shelf_sort'},'shelf:sort'),{disabled:!active,focus:'shelf:sort'});
  if (active && model.canUndoBatch) button(controls,'撤销上次批量整理',()=>perform({type:'shelf_batch_undo'},'shelf:batch'),{focus:'shelf:batch:undo'});
  const listed=[...lots.values()].filter(lot=>lot.listed);
  if(active&&listed.length){
    const selected=new Set();
    const checks=new Map();
    let field;
    const toggle=button(controls,'批量整理',()=>{
      if(field.hidden){
        if(selection)stop();
        field.hidden=false;
        toggle.setAttribute('aria-expanded','true');
        checks.values().next().value?.focus();
      }else{
        field.hidden=true;
        toggle.setAttribute('aria-expanded','false');
        selected.clear();
        recount();
      }
    },{focus:'shelf:batch'});
    toggle.setAttribute('aria-expanded','false');
    toggle.setAttribute('aria-controls','shelf-batch-options');
    field=el(panel,'fieldset',null,'bps-batch');
    field.id='shelf-batch-options';
    field.hidden=true;
    el(field,'legend','整理已挂牌的货物');
    el(field,'p','只整理选中的货物。移回后架不会出售，也不会损失旧物。','bp-muted');
    const choices=el(field,'div',null,'bps-batch-items');
    for(const lot of listed){
      const label=el(choices,'label',null,'bps-batch-lot');
      const check=el(label,'input');
      check.type='checkbox';
      checks.set(lot.id,check);
      el(label,'span',lot.name);
      check.addEventListener('change',()=>{
        if(check.checked)selected.add(lot.id);
        else selected.delete(lot.id);
        recount();
      });
    }
    const actions=el(field,'div',null,'bps-tools');
    const toggleAll=button(actions,'全选',()=>{
      if(selected.size===listed.length)selected.clear();
      else for(const lot of listed)selected.add(lot.id);
      recount();
    });
    const submit=type=>{
      const lotIds=listed.filter(lot=>selected.has(lot.id)).map(lot=>lot.id);
      if(lotIds.length<(type==='shelf_batch_arrange'?2:1))return;
      perform({type,lotIds},'shelf:batch:undo');
    };
    const move=button(actions,'移回后架',()=>submit('shelf_batch_unlist'),{disabled:true});
    const arrange=button(actions,'集中摆放',()=>submit('shelf_batch_arrange'),{disabled:true});
    const count=el(field,'p','','bps-keys');
    count.setAttribute('role','status');
    function recount(){
      for(const [id,check] of checks)check.checked=selected.has(id);
      toggleAll.textContent=selected.size===listed.length?'清空选择':'全选';
      count.textContent='已选 '+selected.size+' / '+listed.length+' 件';
      move.disabled=selected.size===0;
      arrange.disabled=selected.size<2;
    }
    field.addEventListener('keydown',e=>{
      if(e.key!=='Escape')return;
      e.preventDefault();e.stopPropagation();
      toggle.click();toggle.focus();
    });
    recount();
  }
  panel.addEventListener('keydown',e=>{
    if (!active||!selection||/^(SELECT|TEXTAREA|INPUT)$/.test(e.target?.tagName??'')) return;
    // Keep Escape in the shelf when a lot is selected; do not leave the shop.
    if (e.key==='Escape') {e.preventDefault();e.stopPropagation();stop();return;}
    if (e.key==='r'||e.key==='R') {e.preventDefault();flip();return;}
    const dirs={ArrowUp:[0,-1],ArrowDown:[0,1],ArrowLeft:[-1,0],ArrowRight:[1,0]};
    if (!board||!board.contains(e.target)||!Object.hasOwn(dirs,e.key)) return;
    const [dx,dy]=dirs[e.key];
    e.preventDefault();
    focusCell(cellX+dx,cellY+dy,true);
  });
  if (active) note('先选一件货。');
  return panel;
}

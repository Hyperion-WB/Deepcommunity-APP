const format = 'deepcommunity.border-pawn';
const limit = 96 * 1024;
const plain = (s,max) => typeof s==='string' && s.trim().length>0 && s.length<=max &&
  !/[<>\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f\u202a-\u202e\u2066-\u2069]/u.test(s);
const slug = (s) => typeof s==='string' && /^[a-z0-9][a-z0-9-]{1,40}$/.test(s);
const allowed = (o,keys) => o && !Array.isArray(o) && typeof o==='object' &&
  Object.keys(o).every(k=>keys.includes(k));
const list = (a,min,max) => Array.isArray(a)&&a.length>=min&&a.length<=max;
const actions = Object.freeze(['sell','return','keep','repair','archive']);
const art = Object.freeze(['watch','radio','beacon','logbook','lens','battery','key','tin','map','token','musicbox','compass']);
function fail(where, detail) { throw new Error(where+'：'+detail); }
export function checkContentPack(input) {
  if (typeof input!=='string'||new TextEncoder().encode(input).length>limit) fail('文件','应为不超过 96 KiB 的 JSON');
  let doc;
  try {doc=JSON.parse(input);} catch{fail('文件','JSON 格式不正确');}
  if(!allowed(doc,['format','schemaVersion','id','title','author','summary','cases'])||doc.format!==format||doc.schemaVersion!==1||
    !slug(doc.id)||!plain(doc.title,50)||!plain(doc.author,40)||!plain(doc.summary,500)||!list(doc.cases,1,12))fail('内容包','版本、基本信息或案件数量无效');
  const keys=new Set();
  for(const [k,c] of doc.cases.entries()) {
    const w='委托 '+(k+1);
    if(!allowed(c,['id','title','speaker','opening','item','clues','outcomes'])||!slug(c.id)||!plain(c.title,55)||
      !plain(c.speaker,45)||!plain(c.opening,480)||keys.has(c.id))fail(w,'委托信息无效、或 ID 重复');
    keys.add(c.id);
    if(!allowed(c.item,['name','art','description'])||!plain(c.item.name,60)||!art.includes(c.item.art)||!plain(c.item.description,260))fail(w,'物件信息无效');
    const clueIds=new Set();
    if(!list(c.clues,1,4))fail(w,'应有 1 到 4 条鉴定线索');
    for(const clue of c.clues) {
      if(!allowed(clue,['id','name','text'])||!slug(clue.id)||!plain(clue.name,35)||!plain(clue.text,240)||clueIds.has(clue.id))fail(w,'线索无效或 ID 重复');
      clueIds.add(clue.id);
    }
    if(!list(c.outcomes,2,4))fail(w,'应有 2 到 4 个结果');
    const seen=new Set();
    for(const o of c.outcomes){
      if(!allowed(o,['action','label','ending','requires'])||!actions.includes(o.action)||seen.has(o.action)||
        !plain(o.label,40)||!plain(o.ending,400)||(o.requires!==undefined&&!clueIds.has(o.requires)))fail(w,'结果无效，或引用了不存在的线索');
      seen.add(o.action);
    }
    if(!c.outcomes.some(o=>o.requires===undefined))fail(w,'至少保留一个无需鉴定线索即可选择的结果');
  }
  return doc;
}

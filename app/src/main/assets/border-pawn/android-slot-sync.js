// Android-only local storage facade. Native owns HTTP, consent, account identity and backups.
// No JavascriptInterface, postMessage, remote script, endpoint, or credential.
const MAX=512*1024, ENTRY=480*1024, LOCAL=2*1024*1024, names=["story","guest","stall","shop","night-seed","night-story","night-roam"];
const ident=/^[A-Za-z0-9_-]{1,80}$/;
const bytes=s=>new TextEncoder().encode(s).length;
const validSlot=x=>Number.isInteger(x)&&x>=1&&x<=3;
const obj=x=>x&&typeof x==="object"&&!Array.isArray(x);
function validWeek(k){
  if(!/^weekly:\d{4}-\d{2}-\d{2}$/.test(k))return false;
  const d=new Date(k.slice(7)+"T00:00:00Z");
  return !Number.isNaN(+d)&&d.getUTCDay()===1&&d.toISOString().slice(0,10)===k.slice(7);
}
function normalized(data,limit=MAX){
  if(!obj(data)||Object.keys(data).length!==2||data.schema!==1||!obj(data.entries)||
    Object.keys(data.entries).length>128)throw Error("invalid save");
  const result={};
  for(const k of Object.keys(data.entries).sort()){
    const v=data.entries[k];
    if(!(names.includes(k)||validWeek(k))||typeof v!=="string"||v.includes("\0")||bytes(v)>(limit===MAX?ENTRY:LOCAL)||
      !(k==="night-seed"?/^[a-zA-Z0-9_-]{1,100}$/.test(v):obj(JSON.parse(v))))throw Error("invalid entry");
    result[k]=v;
  }
  const packed=JSON.stringify({schema:1,entries:result});
  if(bytes(packed)>limit)throw Error("save too large");
  return packed;
}
function parseKey(base,key){
  if(key===base)return [1,"story"];
  if(typeof key!=="string"||!key.startsWith(base+":"))return null;
  const tail=key.slice(base.length+1);let m;
  if((m=/^slot-([23])$/.exec(tail)))return [+m[1],"story"];
  if((m=/^guest:([123])$/.exec(tail)))return [+m[1],"guest"];
  if((m=/^(stall|shop):([012])$/.exec(tail)))return [+m[2]+1,m[1]];
  if((m=/^night:([123]):(seed|border-pawn:night:v1:(story|roam|weekly:\d{4}-\d{2}-\d{2}))$/.exec(tail)))
    return [+m[1],m[2]==="seed"?"night-seed":m[3].startsWith("weekly:")?m[3]:"night-"+m[3]];
  return null;
}
export function createNativePawnSync(storage){
  let prefix="",owner=null,reload=()=>{},validate=()=>true;
  const accountKey=(id,slot)=>prefix+":native-account:v1:"+id+":"+slot;
  const empty=()=>({schema:1,entries:{}});
  const load=(id,slot)=>{
    const raw=storage.getItem(accountKey(id,slot));return raw?JSON.parse(normalized(JSON.parse(raw),LOCAL)):empty();
  };
  const old=(slot)=>{
    const d=empty();
    for(let i=0;i<storage.length;i++){
      const k=storage.key(i), p=parseKey(prefix,k);
      if(p?.[0]===slot)d.entries[p[1]]=storage.getItem(k);
    }
    return normalized(d);
  };
  function snapshot(id,slot,legacy=false){
    if(id!==owner||!owner||!validSlot(slot))return null;
    try{return legacy?old(slot):normalized(load(id,slot));}
    catch{return null;}
  }
  function apply(id,slot,expected,data,expectedLegacy=null){
    if(id!==owner||!owner||!validSlot(slot))return "account";
    try{
      if(snapshot(id,slot)!==expected||expectedLegacy!==null&&snapshot(id,slot,true)!==expectedLegacy)return "changed";
      const next=normalized(JSON.parse(data));
      if(!validate(slot,JSON.parse(next).entries))return "incompatible";
      storage.setItem(accountKey(id,slot),next);
      try{reload();}catch{} // Storage commit was atomic; native labels the saved operation as complete.
      return "ok";
    }catch{return "invalid";}
  }
  return {
    mount(base,onReload,onValidate){prefix=base;reload=onReload;if(typeof onValidate==="function")validate=onValidate;},
    read(key){
      const p=parseKey(prefix,key);
      if(!owner||!p)return storage.getItem(key);
      return load(owner,p[0]).entries[p[1]]??null;
    },
    write(key,value){
      const p=parseKey(prefix,key);
      if(!owner||!p){storage.setItem(key,value);return;}
      const doc=load(owner,p[0]);doc.entries[p[1]]=value;
      storage.setItem(accountKey(owner,p[0]),normalized(doc,LOCAL));
    },
    bind(id){
      if(id!==null&&!ident.test(id)||!prefix)return false;
      if(id===owner)return true;
      owner=id;try{reload();}catch{}return true;
    },
    snapshot,apply,
  };
}
export const nativePawnSync=createNativePawnSync(typeof localStorage==="undefined"?null:localStorage);
if(typeof window!=="undefined"){
  let prepared="",parts=null;
  const namesForApply=["expected","replacement","legacy"], chunk=8000;
  Object.defineProperty(window,"NativePawnSlot",{
    value:Object.freeze({
      bind:id=>{prepared="";parts=null;return nativePawnSync.bind(id);},
      prepare:(id,slot,legacy)=>{prepared=nativePawnSync.snapshot(id,slot,legacy);return prepared?.length??-1;},
      readPart:offset=>{
        if(!Number.isInteger(offset)||offset<0||typeof prepared!=="string"||offset>=prepared.length)return null;
        let at=Math.min(offset+chunk,prepared.length);
        if(at<prepared.length&&prepared.charCodeAt(at-1)>=0xD800&&prepared.charCodeAt(at-1)<=0xDBFF)at--;
        return prepared.slice(offset,at);
      },
      release:()=>{prepared="";parts=null;return true;},
      start:()=>{parts={expected:"",replacement:"",legacy:""};return true;},
      add:(name,part)=>{
        if(!parts||!namesForApply.includes(name)||typeof part!=="string"||part.length>chunk||parts[name].length+part.length>MAX)return false;
        parts[name]+=part;
        return true;
      },
      commit:(id,slot)=>{
        const buffer=parts;parts=null;
        return buffer?nativePawnSync.apply(id,slot,buffer.expected,buffer.replacement,buffer.legacy||null):"invalid";
      }
    })
  });
}

import {checkContentPack} from './mod-format.js';
import {example} from './mod-example.js';

const field=document.getElementById('pack');
const status=document.getElementById('status');
document.getElementById('load-example').addEventListener('click',()=>{
  field.value=JSON.stringify(example,null,2);
  status.textContent='已载入示例。可以直接修改，然后检查。';
  field.focus();
});
document.getElementById('validate-pack').addEventListener('click',()=>{
  if(!field.value.trim()){status.textContent='还没有粘贴内容。';return;}
  try {
    if(new TextEncoder().encode(field.value).length>96*1024)throw new Error('内容超过 96 KiB');
    const d=checkContentPack(field.value);
    status.textContent='检查通过：'+d.title+'，'+d.cases.length+' 个委托。内容只在本机检查，尚未发布。';
  }catch(e){status.textContent='检查未通过：'+e.message;}
});

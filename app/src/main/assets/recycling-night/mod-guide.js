import {parseMod} from './mod-format.js';
const input=document.getElementById('mod-text'), output=document.getElementById('result');
const example="{\n  \"format\": \"deepcommunity.recycling-night\",\n  \"schemaVersion\": 1,\n  \"id\": \"night-stall-radio\",\n  \"title\": \"夜宵摊的收音机\",\n  \"author\": \"你的署名\",\n  \"summary\": \"替街口夜宵摊修两台收音机。内容包制作示例，不影响正式游戏进度。\",\n  \"orders\": [\n    {\n      \"id\": \"restore-radio\",\n      \"title\": \"收摊之前\",\n      \"brief\": \"老板说两台都得修好，一台放柜台，一台带给开夜班车的哥哥。\",\n      \"ending\": \"试音的时候，摊主认出了老电台的报时声。\",\n      \"hint\": \"让货物先进入维修台，再经过质检台。\",\n      \"level\": {\n        \"width\": 6, \"height\": 3, \"budget\": 12, \"power\": 3, \"ticks\": 24,\n        \"allowed\": [\"belt\", \"repair\", \"test\"],\n        \"goals\": {\"checked.radio\": 2},\n        \"fixtures\": [\n          {\"x\": 0, \"y\": 1, \"type\": \"source\", \"dir\": \"e\", \"items\": [\"broken.radio\", \"broken.radio\"]},\n          {\"x\": 5, \"y\": 1, \"type\": \"sink\", \"dir\": \"e\", \"accept\": [\"checked.radio\"]}\n        ]\n      },\n      \"solution\": [\n        {\"x\": 1, \"y\": 1, \"type\": \"repair\", \"dir\": \"e\"},\n        {\"x\": 2, \"y\": 1, \"type\": \"belt\", \"dir\": \"e\"},\n        {\"x\": 3, \"y\": 1, \"type\": \"test\", \"dir\": \"e\"},\n        {\"x\": 4, \"y\": 1, \"type\": \"belt\", \"dir\": \"e\"}\n      ]\n    }\n  ]\n}\n";
document.getElementById('mod-example').onclick=()=>{
  input.value=example; output.textContent='示例已填入，点「本机检查」可以试跑。';
};
document.getElementById('mod-run').onclick=()=>{
  try {
    const checked=parseMod(input.value);
    output.textContent='通过：'+checked.title+'，'+checked.orders.length+' 张委托的示例蓝图均可达标。';
  } catch(e){ output.textContent='检查未通过：'+e.message; }
};

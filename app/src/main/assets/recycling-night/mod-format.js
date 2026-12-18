import { LIMITS, validateLayout, runSimulation } from './engine.js';

export const MOD_FORMAT = 'deepcommunity.recycling-night';
export const MOD_SCHEMA_VERSION = 1;
export const MAX_MOD_BYTES = 128 * 1024;
const idPattern = /^[a-z0-9][a-z0-9-]{0,47}$/;
const tokenPattern = /^[\p{L}\p{N}][\p{L}\p{N}_.-]{0,49}$/u;
const docText = (v, n) => typeof v === 'string' && v.trim().length > 0 && v.length <= n &&
  !/[\u0000-\u0008\u000b\u000c\u000e-\u001f\u007f\u202a-\u202e\u2066-\u2069]/u.test(v) && !/[<>]/.test(v);
const fields = (object, names) => {
  if (!object || typeof object !== 'object' || Array.isArray(object)) return false;
  return Object.keys(object).every((key) => names.includes(key));
};
const hasOwn = (o, k) => Object.prototype.hasOwnProperty.call(o, k);

function checkOrder(order, index) {
  const label = '委托 ' + (index + 1);
  if (!fields(order, ['id','title','brief','ending','hint','level','solution']) || !idPattern.test(order.id ?? '') ||
      typeof order.id !== 'string' || !docText(order.title, 50) || !docText(order.brief, 500) ||
      !docText(order.ending, 320) || (order.hint !== undefined && !docText(order.hint, 240))) {
    throw new Error(label + ' 信息无效');
  }
  const l = order.level;
  if (!fields(l, ['width','height','fixtures','allowed','budget','power','ticks','goals','machineLimits','powerSchedule']) ||
      !Array.isArray(l.fixtures) || !Array.isArray(order.solution) || !Number.isInteger(l.ticks) ||
      l.ticks < 1 || l.ticks > 144 || l.width > 12 || l.height > 12)
    throw new Error(label + ' 工坊尺寸或试跑参数无效');
  const goalKeys = Object.keys(l.goals ?? {});
  const machineLimitKeys = Object.keys(l.machineLimits ?? {});
  if (![...goalKeys, ...machineLimitKeys].every(key => tokenPattern.test(key) &&
      !['constructor','__proto__','prototype'].includes(key)))
    throw new Error(label + ' 物品或设备名称无效');
  if (l.powerSchedule !== undefined && (!Array.isArray(l.powerSchedule) || l.powerSchedule.length < 1 ||
      l.powerSchedule.length > 16 || l.powerSchedule.some(v => !Number.isInteger(v) || v < 0 || v > 32)))
    throw new Error(label + ' 电力模式无效');
  const allowedCell = (cell, names) => fields(cell, names) && typeof cell.dir === 'string' &&
    ['e','s','w','n'].includes(cell.dir);
  if (!l.fixtures.every(f => allowedCell(f, ['x','y','type','dir','items','accept','interval','startTick']) &&
      (f.type === 'source' ? hasOwn(f, 'items') && !hasOwn(f, 'accept') :
          !['items','interval','startTick'].some(k => hasOwn(f,k)))) ||
      !order.solution.every(s => allowedCell(s, ['x','y','type','dir','filter']))) throw new Error(label + ' 工位字段无效');
  for (const f of l.fixtures) {
    for (const k of ['items','accept']) if (Array.isArray(f[k]) && f[k].some(s =>
      typeof s !== 'string' || !tokenPattern.test(s) || ['constructor','__proto__','prototype'].includes(s)))
      throw new Error(label + ' 物品编号无效');
  }
  const checked = validateLayout(l, order.solution);
  if (!checked.ok) throw new Error(label + '：' + checked.errors[0]);
  if (!runSimulation(l, order.solution, Math.min(l.ticks, LIMITS.ticks)).success) throw new Error(label + ' 的示例蓝图未达到交付目标');
}

export function parseMod(raw) {
  if (typeof raw !== 'string' || new TextEncoder().encode(raw).byteLength > MAX_MOD_BYTES)
    throw new Error('只接受 128 KiB 以内的 JSON 内容包');
  let parsed;
  try { parsed = JSON.parse(raw); } catch { throw new Error('不是有效的 JSON'); }
  if (!fields(parsed,['format','schemaVersion','id','title','author','summary','orders']) ||
      parsed.format !== MOD_FORMAT || parsed.schemaVersion !== MOD_SCHEMA_VERSION ||
      typeof parsed.id !== 'string' || !idPattern.test(parsed.id) || !docText(parsed.title, 50) ||
      !docText(parsed.author, 40) || !docText(parsed.summary, 500) || !Array.isArray(parsed.orders) ||
      parsed.orders.length < 1 || parsed.orders.length > 12) throw new Error('内容包信息或版本无效');
  const ids = new Set();
  parsed.orders.forEach((o, i) => {
    checkOrder(o, i);
    if (ids.has(o.id)) throw new Error('委托 ID 不可重复');
    ids.add(o.id);
  });
  return parsed;
}

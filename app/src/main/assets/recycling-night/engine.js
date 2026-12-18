// Deterministic, bounded, synchronous factory simulation. No browser, clock or currency dependencies.
export const DIRECTIONS = Object.freeze(['e', 's', 'w', 'n']);
const dx = [1, 0, -1, 0], dy = [0, 1, 0, -1];
export const LIMITS = Object.freeze({ dimension: 16, ticks: 360, tokens: 180, tokenLength: 50 });
const definition = (label, cost, power, capacity, description) => Object.freeze({ label, cost, power, capacity, description });
export const MACHINES = Object.freeze({
  belt: definition('传送带', 1, 0, 1, '将一件货送向箭头，可从两侧或后方接货。'),
  turn: definition('转向带', 1, 0, 1, '只接来自两侧的货，适合在拐角掉头接线。'),
  splitter: definition('分流器', 2, 0, 2, '在正前与右侧轮流出货；一边堵了，临时走另一边。'),
  merge: definition('合流台', 2, 0, 3, '把多路输入合到正前方。用轮转规则避免一条线总抢不到位置。'),
  buffer: definition('缓存仓', 2, 0, 5, '暂存最多五件同类或不同货物，给下游留出缓冲。'),
  repair: definition('维修台', 3, 2, 2, '通电时维修件；broken. → fixed.。'),
  test: definition('质检台', 3, 1, 2, '修好的货验收后直出，故障货由右侧返修。'),
  pair: definition('配对台', 4, 2, 4, '两件同款已验货物合为一对；不同款不会被误配。'),
  sorter: definition('分拣器', 3, 1, 2, '匹配所选类别的货直行，其余右转。支持类名前缀。'),
  battery: definition('储能器', 3, 0, 1, '用当前的闲置供电充电，缺电时放电。不传送货物。'),
  packer: definition('装箱台', 3, 2, 2, '将已验收的单件或成对零件装箱。'),
  cleaner: definition('清洗台', 3, 1, 2, '脏货先清洗成待修件，再进维修台。'),
});
const fixed = new Set(['source', 'sink', 'wall']);
const owns = (obj, key) => Object.prototype.hasOwnProperty.call(obj, key);
const dirs = (d) => d == null ? 0 : Number.isInteger(d) && d >= 0 && d < 4 ? d : DIRECTIONS.indexOf(d);
const right = (d) => (d + 1) % 4;
const tokenRegex = /^[\p{L}\p{N}][\p{L}\p{N}_.-]*$/u;
const tokenValid = (x) => typeof x === 'string' && x.length <= LIMITS.tokenLength && tokenRegex.test(x);
const int = (x, lo, hi) => Number.isInteger(x) && x >= lo && x <= hi;
const cleanRecord = (x) => x && typeof x === 'object' && !Array.isArray(x);
const key = (x, y) => `${x},${y}`;
const packed = (d) => DIRECTIONS[d] ?? 'e';
const finite = (v, fallback) => Number.isFinite(v) ? v : fallback;
const variant = (item, input, output) => item.startsWith(input + '.') ? `${output}.${item.slice(input.length + 1)}` : null;
const is = (item, prefix) => item.startsWith(prefix + '.');
const outputMatches = (item, filter) => item === filter || item.startsWith(filter + '.') || item.endsWith('.' + filter);

/** Checks declarative data and player layout; errs on unknown and non-finite values. */
export function validateLayout(level, layout) {
  const errors = [];
  let used = 0;
  if (!cleanRecord(level) || !int(level.width, 3, LIMITS.dimension) || !int(level.height, 2, LIMITS.dimension))
    return { ok: false, errors: ['工坊尺寸无效'], used };
  const { width, height } = level;
  const occupied = new Set();
  const allowed = level.allowed === undefined ? Object.keys(MACHINES) : level.allowed;
  if (!Array.isArray(allowed) || allowed.some((m) => !owns(MACHINES, m))) errors.push('机器清单无效');
  if (level.budget !== undefined && !int(level.budget, 0, width * height * 4)) errors.push('工位预算无效');
  if (level.power !== undefined && !int(level.power, 0, width * height * 2)) errors.push('电力上限无效');
  if (level.ticks !== undefined && !int(level.ticks, 1, LIMITS.ticks)) errors.push('试跑步数无效');
  if (level.machineLimits !== undefined && (!cleanRecord(level.machineLimits) ||
      Object.entries(level.machineLimits).some(([m, n]) => !owns(MACHINES, m) || !int(n, 0, width * height)))) errors.push('机器数量限制无效');
  if (!cleanRecord(level.goals) || !Object.keys(level.goals).length || Object.entries(level.goals).length > 12 ||
      Object.entries(level.goals).some(([id, quantity]) => !tokenValid(id) || !int(quantity, 1, LIMITS.tokens))) errors.push('订单目标无效');
  if (!Array.isArray(level.fixtures) || level.fixtures.length > width * height) errors.push('固定工位无效');
  if (!Array.isArray(layout) || layout.length > width * height) errors.push('蓝图无效');
  let tokenCount = 0, sources = 0, sinks = 0;
  const counts = Object.create(null);
  const checkCell = (cell, fixture) => {
    if (!cleanRecord(cell) || !int(cell.x, 0, width - 1) || !int(cell.y, 0, height - 1)) {
      errors.push('有工位超出工坊范围');
      return;
    }
    const k = key(cell.x, cell.y);
    if (occupied.has(k)) errors.push('有工位重复：' + k);
    occupied.add(k);
    if (dirs(cell.dir) < 0) errors.push('有工位朝向无效：' + k);
    if (fixture) {
      if (!fixed.has(cell.type)) errors.push('固定工位类型无效：' + k);
      if (cell.type === 'source') {
        sources++;
        if (!Array.isArray(cell.items) || !cell.items.length || cell.items.length > LIMITS.tokens ||
          cell.items.some((x) => !tokenValid(x))) errors.push('来料清单无效：' + k);
        if (cell.interval !== undefined && !int(cell.interval, 1, LIMITS.ticks)) errors.push('来料节拍无效：' + k);
        if (cell.startTick !== undefined && !int(cell.startTick, 0, LIMITS.ticks)) errors.push('来料开始步数无效：' + k);
        tokenCount += Array.isArray(cell.items) ? cell.items.length : 0;
      }
      if (cell.type === 'sink') {
        sinks++;
        if (cell.min !== undefined && !int(cell.min, 1, LIMITS.tokens)) errors.push('交付口最低数量无效：' + k);
        if (cell.accept !== undefined && (!Array.isArray(cell.accept) || !cell.accept.length || cell.accept.length > 32 ||
            cell.accept.some((x) => !tokenValid(x)))) errors.push('交付口规则无效：' + k);
      }
    } else {
      if (!owns(MACHINES, cell.type)) { errors.push('机器类型无效：' + k); return; }
      const { cost } = MACHINES[cell.type];
      used += cost;
      counts[cell.type] = (counts[cell.type] ?? 0) + 1;
      if (Array.isArray(allowed) && !allowed.includes(cell.type)) errors.push('尚未解锁：' + MACHINES[cell.type].label);
      if (cell.filter !== undefined && !tokenValid(cell.filter)) errors.push('分拣类别无效：' + k);
    }
  };
  if (Array.isArray(level.fixtures) && level.fixtures.length <= width * height) level.fixtures.forEach((x) => checkCell(x, true));
  if (Array.isArray(layout) && layout.length <= width * height) layout.forEach((x) => checkCell(x, false));
  if (tokenCount > LIMITS.tokens) errors.push('来料总量超限');
  if (!sources || !sinks) errors.push('至少需要一个来料台和一个交付口');
  if (used > finite(level.budget, Infinity)) errors.push('超出工位预算');
  if (cleanRecord(level.machineLimits)) for (const [m, n] of Object.entries(level.machineLimits)) {
    if (owns(MACHINES, m) && counts[m] > n) errors.push(`${MACHINES[m].label}最多可放 ${n} 台`);
  }
  return { ok: errors.length === 0, errors, used };
}

/** Creates an independent mutable simulation state, no level/layout objects are mutated. */
export function createSimulation(level, layout = []) {
  const validation = validateLayout(level, layout);
  const state = {
    tick: 0, stopAt: validation.ok ? (level.ticks ?? 120) : 0, delivered: Object.create(null), totalMoved: 0,
    powerUsed: 0, peakPower: 0, powerBudget: validation.ok ? (level.power ?? 8) : 0,
    tileMap: new Map(), tiles: [], goals: validation.ok ? { ...level.goals } : {},
    lastMoves: [], lastDelivered: [], idleTicks: 0, done: false, attempts: 0, ...validation,
  };
  if (!validation.ok) return state;
  state.tiles = [...level.fixtures, ...layout].map((c) => ({
    x: c.x, y: c.y, type: c.type, direction: dirs(c.dir), filter: c.filter ?? '',
    input: c.type === 'source' ? c.items.slice() : [],
    accepted: c.type === 'sink' ? new Set(c.accept ?? Object.keys(state.goals)) : null,
    min: c.min ?? 0, received: 0,
    startTick: c.startTick ?? 0, interval: c.interval ?? 2, queue: [],
    cursor: 0, alternate: false, charge: 0, jam: null, processed: 0,
  })).sort((a, b) => a.y - b.y || a.x - b.x);
  state.tileMap = new Map(state.tiles.map((c) => [key(c.x, c.y), c]));
  return state;
}

function reportSuccess(state) {
  return state.ok && Object.entries(state.goals).every(([kind, n]) => (state.delivered[kind] ?? 0) >= n) &&
    state.tiles.every((c) => c.type !== 'sink' || c.received >= c.min);
}

export function reportSimulation(state) {
  return {
    tick: state.tick, ticks: state.stopAt, delivered: { ...state.delivered },
    moves: state.lastMoves.slice(), deliveredThisTick: state.lastDelivered.slice(),
    jams: state.tiles.filter((c) => c.jam).map(({ x, y, jam }) => ({ x, y, reason: jam })),
    tiles: state.tiles.map((c) => ({
      x: c.x, y: c.y, type: c.type, dir: packed(c.direction), items: c.queue.map((p) => p.item),
      jam: c.jam, processed: c.processed,
      ...(c.type === 'source' ? { remaining: c.input.length - c.cursor } : {}),
      ...(c.type === 'battery' ? { charge: c.charge } : {}),
      ...(c.type === 'sink' ? { received: c.received, min: c.min } : {}),
    })),
    success: reportSuccess(state), used: state.used, powerUsed: state.powerUsed, peakPower: state.peakPower,
    powerBudget: state.powerBudget, totalMoved: state.totalMoved, done: state.done,
    throughput: state.tick > 0 ? Math.round(1000 * Object.values(state.delivered).reduce((n, v) => n + v, 0) / state.tick) / 1000 : 0,
    stall: state.idleTicks >= 8 && state.tiles.some((c) => c.queue.length > 0),
    errors: state.errors.slice(),
  };
}

const processed = (item) => ({ item, prepared: true });
const waiting = (item) => ({ item, prepared: false });
const transform = (c, canPower) => {
  const at = c.queue.findIndex((p) => !p.prepared);
  if (at < 0) return 0;
  const p = c.queue[at];
  const mark = (item) => { c.queue[at] = processed(item); c.processed++; return 1; };
  const machine = MACHINES[c.type];
  const power = () => {
    if (canPower(machine.power)) return true;
    c.jam = 'power';
    return false;
  };
  const improvise = (input, output) => {
    const v = variant(p.item, input, output);
    if (v === null) { c.jam = 'wrong-item'; return 0; }
    return power() ? mark(v) : 0;
  };
  switch (c.type) {
    case 'repair': return improvise('broken', 'fixed');
    case 'cleaner': return improvise('dirty', 'broken');
    case 'test':
      if (is(p.item, 'broken')) return power() ? mark(p.item) : 0;
      return improvise('fixed', 'checked');
    case 'packer': {
      const v = variant(p.item, 'paired', 'boxed') ?? variant(p.item, 'checked', 'boxed');
      if (v === null) { c.jam = 'wrong-item'; return 0; }
      return power() ? mark(v) : 0;
    }
    case 'pair': {
      const v = variant(p.item, 'checked', 'paired');
      if (v === null) { c.jam = 'wrong-item'; return 0; }
      // Find any same-kind pair so a mixed front item cannot prevent other pairs.
      for (let i = 0; i < c.queue.length; i++) {
        if (c.queue[i].prepared || !is(c.queue[i].item, 'checked')) continue;
        const first = c.queue[i].item;
        const match = c.queue.findIndex((q, j) => j > i && !q.prepared && q.item === first);
        if (match < 0) continue;
        if (!power()) return 0;
        c.queue[i] = processed(variant(first, 'checked', 'paired'));
        c.queue.splice(match, 1);
        c.processed++;
        return 1;
      }
      c.jam = 'need-pair';
      return 0;
    }
    case 'sorter': return power() ? mark(p.item) : 0;
    default:
      c.queue[at] = processed(p.item);
      return 0;
  }
};

const targetFor = (c, item) => {
  const { direction: d } = c;
  switch (c.type) {
    case 'splitter': return c.alternate ? [right(d), d] : [d, right(d)];
    case 'test': return [is(item, 'broken') ? right(d) : d];
    case 'sorter': return [!c.filter || outputMatches(item, c.filter) ? d : right(d)];
    default: return [d];
  }
};

const reject = (target, incoming, item, reserved) => {
  if (!target || ['wall', 'source', 'battery'].includes(target.type)) return 'no-path';
  if (target.type === 'sink') return target.accepted.has(item) ? null : 'not-accepted';
  // Positive direction is spatial movement, independently of the target's output.
  if (target.type === 'turn' && (target.direction - incoming + 4) % 2 === 0) return 'wrong-way';
  if ((target.direction - incoming + 4) % 4 === 2) return 'wrong-way';
  return target.queue.length + (reserved.get(target) ?? 0) >= MACHINES[target.type].capacity ? 'full' : null;
};

function advanceSimulation(state) {
  if (!state.ok || state.done || state.tick >= state.stopAt) return;
  state.tick++;
  state.lastMoves = [];
  state.lastDelivered = [];
  let progress = 0;
  let gridPower = state.powerBudget;
  const batteries = state.tiles.filter((c) => c.type === 'battery');
  let used = 0;

  function canPower(watts) {
    if (!watts) return true;
    if (gridPower + batteries.reduce((n, c) => n + c.charge, 0) < watts) return false;
    let remainder = Math.max(0, watts - gridPower);
    gridPower = Math.max(0, gridPower - watts);
    for (const c of batteries) {
      const take = Math.min(remainder, c.charge);
      c.charge -= take;
      remainder -= take;
      if (!remainder) break;
    }
    used += watts;
    return true;
  }
  // Rotate admission order deterministically for shared sinks/merge tiles.
  const start = (state.tick - 1) % Math.max(1, state.tiles.length);
  const order = [...state.tiles.slice(start), ...state.tiles.slice(0, start)];
  for (const c of order) {
    c.jam = null;
    if (c.type === 'source') {
      if (!c.queue.length && c.cursor < c.input.length && state.tick > c.startTick &&
          (state.tick - 1 - c.startTick) % c.interval === 0) {
        c.queue.push(processed(c.input[c.cursor++]));
        progress++;
      }
    } else if (owns(MACHINES, c.type)) progress += transform(c, canPower);
  }
  state.powerUsed = used;
  state.peakPower = Math.max(state.peakPower, used);
  for (const c of batteries) {
    if (gridPower <= 0) break;
    const stored = Math.min(2, gridPower, 4 - c.charge);
    c.charge += stored;
    gridPower -= stored;
  }

  const reserved = new Map();
  const moves = [];
  for (const c of order) {
    const i = c.type === 'pair' ? c.queue.findIndex((p) => p.prepared) : (c.queue[0]?.prepared ? 0 : -1);
    if (i < 0) continue;
    const { item } = c.queue[i];
    const choices = targetFor(c, item);
    let reason = null;
    let sent = false;
    for (const dir of choices) {
      const target = state.tileMap.get(key(c.x + dx[dir], c.y + dy[dir]));
      const issue = reject(target, dir, item, reserved);
      if (issue === null) {
        moves.push({ c, i, target, item });
        reserved.set(target, (reserved.get(target) ?? 0) + 1);
        sent = true;
        break;
      }
      if (reason === null || issue === 'full') reason = issue;
    }
    if (!sent) c.jam = reason ?? 'no-path';
  }
  for (const { c, i } of moves) {
    c.queue.splice(i, 1);
    c.jam = null;
    if (c.type === 'splitter') c.alternate = !c.alternate;
  }
  for (const { c, target, item } of moves) {
    state.lastMoves.push({ from: [c.x, c.y], to: [target.x, target.y], item });
    if (target.type === 'sink') {
      target.received++;
      state.delivered[item] = (state.delivered[item] ?? 0) + 1;
      state.lastDelivered.push({ x: target.x, y: target.y, item });
    } else {
      target.queue.push(waiting(item));
    }
  }
  progress += moves.length;
  state.totalMoved += moves.length;
  state.idleTicks = progress ? 0 : state.idleTicks + 1;
  // Never terminate a long-gap level while a scheduled arrival remains.
  state.done = state.tick >= state.stopAt || (state.tiles.every((c) => c.queue.length === 0) &&
    state.tiles.every((c) => c.type !== 'source' || c.cursor >= c.input.length));
}

/** Advance one tick. Calling after completion is idempotent. */
export function stepSimulation(state) {
  advanceSimulation(state);
  return reportSimulation(state);
}

/** Headless preview, no rendering cost inside the simulation loop. */
export function runSimulation(level, layout = [], ticks = level?.ticks ?? 120) {
  const state = createSimulation(level, layout);
  const cap = Math.max(0, Math.min(state.stopAt, Math.trunc(finite(ticks, state.stopAt))));
  for (let i = 0; i < cap && !state.done; i++) advanceSimulation(state);
  return reportSimulation(state);
}

export const ARCHETYPES = Object.freeze(['repair','test','split','pair','return','battery','box','sort','merge','multi','clean']);
const stages = (...ids) => Object.keys(MACHINES).filter((type) => ids.includes(type));
const choicesByArchetype = {
  repair: stages('belt','turn','repair'),
  test: stages('belt','turn','repair','test','buffer'),
  split: stages('belt','turn','repair','test','splitter','merge','buffer'),
  pair: stages('belt','turn','repair','test','splitter','merge','buffer','pair'),
  return: stages('belt','turn','repair','test','splitter','merge','buffer','pair'),
  battery: stages('belt','turn','repair','test','buffer','pair','battery'),
  box: stages('belt','turn','repair','test','splitter','merge','buffer','pair','battery','packer'),
  sort: stages('belt','turn','repair','test','splitter','merge','buffer','pair','battery','packer','sorter'),
  merge: stages('belt','turn','repair','test','splitter','merge','buffer','pair','battery','packer','sorter'),
  multi: Object.keys(MACHINES),
  clean: stages('belt','turn','cleaner','repair','test','buffer'),
};
/**
 * Generates a deterministic authored-template level and a known legal layout.
 * `solution` is for QA/opt-in assistance, never applied by default.
 * Rotations preserve handedness; obstructions never overwrite the witness.
 */
export function buildLevel({ id, archetype = 'repair', kind = 'arcade', count = 3, variant: seed = 0 } = {}) {
  if (!owns(choicesByArchetype, archetype)) throw new Error('未知工坊模板');
  if (!tokenValid(kind) || kind.length > LIMITS.tokenLength - 12 || !int(count, 1, 12)) throw new Error('来料参数无效');
  seed = Number.isSafeInteger(seed) ? Math.abs(seed) : 0;
  const w = 9 + seed % 3;
  const h = 7 + Math.floor(seed / 3) % 2;
  const fixtures = [], solution = [];
  const add = (x, y, type, dir = 'e', rest = {}) => solution.push({ x, y, type, dir, ...rest });
  const source = (x, y, items, opt = {}) => fixtures.push({ x, y, type: 'source', dir: 'e', items, ...opt });
  const sink = (x, y, item, opt = {}) => fixtures.push({ x, y, type: 'sink', dir: 'e', accept: [item], ...opt });
  const at = (name, suffix = kind) => `${name}.${suffix}`;
  const items = (name, n = count, suffix = kind) => Array.from({ length: n }, () => at(name, suffix));
  const alt = `${kind}-alt`;
  const goals = {};
  let power = 8, end = 120, leeway = 3;
  // Keep long linear runs in part of the map; belts can be rerouted around blockers and fixtures.
  const pad = (start, to, y) => { for (let x = start; x < to; x++) add(x, y, 'belt'); };
  const y = 2;
  const gate = 4 + seed % 3;
  switch (archetype) {
    case 'repair':
      source(0,y,items('broken'));
      add(1,y,'repair');
      if (seed === 0 || seed % 3 === 1) {
        pad(2,gate,y);
        sink(gate,y,at('fixed'));
      } else {
        // First practice corners with a one-axis detour, then add a second turn
        // around a wider unmovable island. The arrow change is meaningful, not cosmetic.
        const rise = 1 + (seed % 2);
        const bend = 2 + (Math.floor(seed / 3) % 2);
        pad(2,bend,y);
        add(bend,y,'turn','s');
        for (let d = 1; d < rise; d++) add(bend,y+d,'belt','s');
        add(bend,y+rise,'turn','e');
        const exit = Math.max(bend + 2,gate);
        pad(bend+1,exit,y+rise);
        for (let xx = bend + 1; xx <= exit; xx++) fixtures.push({x:xx,y,type:'wall',dir:'e'});
        if (rise === 2 && seed % 4 === 2) {
          add(exit,y+rise,'turn','s');
          sink(exit,y+rise+1,at('fixed'));
        } else sink(exit,y+rise,at('fixed'));
      }
      goals[at('fixed')] = count;
      break;
    case 'test':
      source(0,y,items('broken'));
      add(1,y,'repair'); add(2,y,'test');
      if (seed === 0 || seed % 3 === 1) {
        pad(3,gate,y);
        sink(gate,y,at('checked'));
      } else {
        const exit = gate + 1;
        add(3,y,'turn','s');
        add(3,y+1,'turn','e');
        pad(4,exit,y+1);
        for (let xx = 4; xx <= exit; xx++) fixtures.push({x:xx,y,type:'wall',dir:'e'});
        add(exit,y+1,'turn','s');
        sink(exit,y+2,at('checked'));
        leeway = 2;
      }
      goals[at('checked')] = count;
      break;
    case 'split': {
      const first = Math.ceil((count + 1) / 2), second = Math.floor((count + 1) / 2);
      source(0,y,items('broken',first + second));
      add(1,y,'repair'); add(2,y,'splitter');
      pad(3,gate,y);
      add(2,y + 1,'belt','s');
      sink(gate,y,at('fixed'),{ min:first }); sink(2,y + 2,at('fixed'),{ min:second });
      goals[at('fixed')] = first + second;
      break;
    }
    case 'pair':
      source(0,y,items('broken',count * 2));
      add(1,y,'repair'); add(2,y,'test'); add(3,y,'pair');
      pad(4,gate,y);
      sink(gate,y,at('paired'));
      goals[at('paired')] = count;
      break;
    case 'return': {
      const mixed = [...items('broken', count), ...items('fixed', count)].map((_, i) => i % 2 ? at('fixed') : at('broken'));
      source(0,y,mixed,{ interval:4 });
      add(1,y,'merge'); add(2,y,'test');
      pad(3,gate,y);
      add(2,y+1,'repair','s'); add(2,y+2,'turn','w'); add(1,y+2,'turn','n'); add(1,y+1,'belt','n');
      sink(gate,y,at('checked'));
      goals[at('checked')] = count * 2;
      end = 180;
      break;
    }
    case 'battery':
      source(0,y,items('broken'),{ startTick:5, interval:5 });
      add(1,y,'repair'); add(2,y,'test'); add(1,y+1,'battery');
      pad(3,gate,y);
      sink(gate,y,at('checked'));
      goals[at('checked')] = count;
      power = 1;
      end = 110;
      break;
    case 'box':
      source(0,y,items('broken',count * 2));
      add(1,y,'repair'); add(2,y,'test'); add(3,y,'pair'); add(4,y,'packer');
      pad(5,gate+1,y);
      sink(gate+1,y,at('boxed'));
      goals[at('boxed')] = count;
      power = 5;
      break;
    case 'sort': {
      const mixed = Array.from({length:count * 2},(_,i) => at('broken',i % 2 ? alt : kind));
      source(0,y,mixed);
      add(1,y,'sorter','e',{ filter:at('broken') }); add(2,y,'repair');
      pad(3,gate,y);
      add(1,y+1,'repair','s');
      sink(gate,y,at('fixed')); sink(1,y+2,at('fixed',alt));
      goals[at('fixed')] = count; goals[at('fixed',alt)] = count;
      break;
    }
    case 'merge':
      source(0,y,items('broken'),{ interval:3 });
      source(0,y+2,items('broken',count,alt),{ interval:3 });
      add(1,y,'merge'); add(1,y+1,'belt','n'); add(1,y+2,'turn','n');
      add(2,y,'repair'); add(3,y,'test');
      pad(4,gate,y);
      fixtures.push({x:gate,y,type:'sink',dir:'e',accept:[at('checked'),at('checked',alt)]});
      goals[at('checked')] = count; goals[at('checked',alt)] = count;
      end = 160;
      break;
    case 'clean': {
      const drop = 1 + seed % 2, row = y + drop, exit = gate + 2;
      source(0,y,items('dirty'),{ interval:3 });
      add(1,y,'cleaner'); add(2,y,'repair'); add(3,y,'turn','s');
      for (let k=1;k<drop;k++) add(3,y+k,'belt','s');
      add(3,row,'turn','e'); add(4,row,'test');
      pad(5,exit,row);
      sink(exit,row,at('checked'));
      for (let x=4;x<=exit;x++) for (let py=y;py<row;py++)
        fixtures.push({x,y:py,type:'wall',dir:'e'});
      goals[at('checked')] = count;
      power = 4;
      end = 100;
      leeway = 2;
      break;
    }
    case 'multi':
      source(0,y,items('dirty',count * 2),{interval:3});
      source(0,y+3,items('broken',count,alt),{startTick:2,interval:5});
      add(1,y,'cleaner'); add(2,y,'repair'); add(3,y,'test'); add(4,y,'pair'); add(5,y,'packer');
      add(1,y+3,'repair'); add(2,y+3,'test'); add(3,y+3,'packer'); add(2,y+2,'battery');
      pad(6,7 + (seed % 2),y); pad(4,gate,y+3);
      sink(7 + (seed % 2),y,at('boxed')); sink(gate,y+3,at('boxed',alt));
      goals[at('boxed')] = count; goals[at('boxed',alt)] = count;
      power = 5;
      end = 200;
      leeway = 5;
      break;
  }
  // Two opposite board orientations preserve directional left/right semantics.
  const flip = Math.floor(seed / 4) % 2 === 1;
  const move = (c) => flip ? { ...c, x:w - 1 - c.x, y:h - 1 - c.y, dir:packed((dirs(c.dir) + 2) % 4) } : { ...c };
  const finalFixtures = fixtures.map(move);
  const finalSolution = solution.map(move);
  const forbidden = new Set([...finalFixtures, ...finalSolution].map((c) => key(c.x,c.y)));
  const wallSlots = Math.min(3 + seed % 4, 2 + ARCHETYPES.indexOf(archetype));
  for (let i = 0, n = 0; i < w * h && n < wallSlots; i++) {
    // Periodic contents are consistent for all sessions without requiring a network or RNG.
    const pos = ((seed % (w*h)) * 23 + i * 11) % (w*h);
    const x = pos % w, py = Math.floor(pos / w), k = key(x,py);
    if (forbidden.has(k) || py === 0 || py === h - 1 || x === 0 || x === w - 1) continue;
    finalFixtures.push({x,y:py,type:'wall',dir:'e'});
    forbidden.add(k);
    n++;
  }
  return {
    level: { id: id ?? `${archetype}-${kind}-${seed}`, width:w, height:h, fixtures:finalFixtures,
      goals, allowed:[...choicesByArchetype[archetype]], power,ticks:end,
      budget:finalSolution.reduce((sum, c) => sum + MACHINES[c.type].cost, 0) + leeway },
    solution: finalSolution,
  };
}
